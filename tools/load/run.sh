#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
SCALES="${SCALES:-1 10 50 100}"
SCENARIOS="${SCENARIOS:-browse propose-burst decide-race plan background spike soak}"
SMOKE="${SMOKE:-0}"
DATE="$(date -u +%F)"
COMPOSE=(docker compose -p vera-load --env-file deploy/compose/.env -f deploy/compose/compose.yaml -f tools/load/compose.load.yaml --profile local --profile observability --profile load)
RUNS=()

command -v docker >/dev/null || { echo 'Docker is required for make load.' >&2; exit 1; }
env_value() { awk -F= -v key="$1" '$1 == key { print substr($0, index($0, "=") + 1); exit }' deploy/compose/.env; }
LOAD_USERNAME="${LOAD_USERNAME:-$(env_value VERA_FIRST_ADMIN_EMAIL)}"
LOAD_PASSWORD="${LOAD_PASSWORD:-$(env_value VERA_FIRST_ADMIN_PASSWORD)}"
LOAD_VU_PASSWORD="${LOAD_VU_PASSWORD:-performance-load-user-password}"
test -n "$LOAD_USERNAME" && test -n "$LOAD_PASSWORD" || { echo 'Set the administrator credentials in deploy/compose/.env.' >&2; exit 1; }
export LOAD_USERNAME LOAD_PASSWORD LOAD_VU_PASSWORD
make images

LOAD_DOCKER_CONTEXT="$(mktemp -d /tmp/vera-load-image.XXXXXX)"
# The jar just built: older versions' jars may still lie beside it.
cp "$(ls -t backend/testing/build/libs/testing-*.jar | head -n 1)" "$LOAD_DOCKER_CONTEXT/vera-testing.jar"
cp tools/load/Dockerfile "$LOAD_DOCKER_CONTEXT/Dockerfile"
export LOAD_DOCKER_CONTEXT

cleanup() { "${COMPOSE[@]}" down --volumes --remove-orphans >/dev/null 2>&1 || true; }
cleanup_all() {
  status=$?
  if [ "$status" -ne 0 ]; then
    while IFS= read -r service; do
      container_id="$("${COMPOSE[@]}" ps -q "$service" 2>/dev/null || true)"
      [ -n "$container_id" ] || continue
      "${COMPOSE[@]}" logs --no-color "$service" >&2 || true
    done < <("${COMPOSE[@]}" config --services 2>/dev/null || true)
  fi
  cleanup
  rm -rf "$LOAD_DOCKER_CONTEXT"
  return "$status"
}
"${COMPOSE[@]}" down --volumes --remove-orphans >/dev/null 2>&1 || true
trap cleanup_all EXIT

for scale in $SCALES; do
  run="tools/load/out/${DATE}-${scale}x"
  mkdir -p "$run"
  bun seeds/tools/seed-volume.ts --scale "$scale" --out seeds/volume.json
  bun tools/load/counts.ts seeds/volume.json > "$run/counts.json"
  "${COMPOSE[@]}" up -d --wait
  "${COMPOSE[@]}" stop api worker
  "${COMPOSE[@]}" up -d --build seed-loader
  for attempt in $(seq 1 180); do
    if docker run --rm --network vera-load_default oven/bun:1.4.3 bun -e 'const r=await fetch("http://seed-loader:8081/actuator/health");process.exit(r.ok?0:1)' >/dev/null 2>&1; then break; fi
    sleep 2
  done
  if ! docker run --rm --network vera-load_default oven/bun:1.4.3 bun -e 'const r=await fetch("http://seed-loader:8081/_engine/reset",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({seed:"volume"})});if(!r.ok){console.error(await r.text());process.exit(1)}'; then
    "${COMPOSE[@]}" logs --no-color seed-loader >&2 || true
    exit 1
  fi
  "${COMPOSE[@]}" up -d --wait api worker
  for scenario in $SCENARIOS; do
    script="tools/load/${scenario}.js"
    test -f "$script" || { echo "Unknown load scenario: $scenario" >&2; exit 1; }
    name="${scenario}"
    case "$scenario" in
      # Readers of every page at the widest reach: the heaviest queries. A new curator holds no
      # custody or category, so would see (and decide) nothing.
      browse|background|soak) role=admin; account_count="${VUS:-50}" ;;
      propose-burst) role=staff; account_count=20 ;;
      decide-race) role=admin; account_count=$((${RACE_PROPOSALS:-4} * ${RACE_CURATORS_PER_PROPOSAL:-3})) ;;
      plan) role=dig-curator; account_count="${VUS:-10}" ;;
      spike) role=admin; account_count=200 ;;
      *) echo "No account role defined for scenario: $scenario" >&2; exit 1 ;;
    esac
    accounts="$run/accounts-${scenario}.json"
    docker run --rm --network vera-load_default -v "$ROOT:/work" -w /work \
      -e API_URL="${API_URL:-http://frontend:8080/api}" -e AUTH_URL="http://seed-loader:8081/api" \
      -e LOAD_USERNAME="$LOAD_USERNAME" -e LOAD_PASSWORD="$LOAD_PASSWORD" -e LOAD_VU_PASSWORD="$LOAD_VU_PASSWORD" \
      -e RACE_PROPOSALS="${RACE_PROPOSALS:-4}" -e RACE_CURATORS_PER_PROPOSAL="${RACE_CURATORS_PER_PROPOSAL:-3}" \
      oven/bun:1.4.3 bun tools/load/accounts.ts "$scenario" "$account_count" "$role" "$accounts"
    if [ "$SMOKE" = 1 ] && [ "$scenario" = soak ]; then export SMOKE=1; fi
    docker run --rm --user "$(id -u):$(id -g)" --network vera-load_default -v "$ROOT:/work" -w /work \
      -e API_URL="${API_URL:-http://frontend:8080/api}" \
      -e AUTH_URL="http://seed-loader:8081/api" -e LOAD_ACCOUNTS_FILE="/work/$accounts" \
      -e RACE_PROPOSALS="${RACE_PROPOSALS:-4}" -e RACE_CURATORS_PER_PROPOSAL="${RACE_CURATORS_PER_PROPOSAL:-3}" \
      -e SMOKE="$SMOKE" -e DURATION="${DURATION:-}" -e VUS="${VUS:-}" -e PROPOSAL_ITEMS="${PROPOSAL_ITEMS:-}" \
      grafana/k6:0.56.0 run --summary-export "$run/${name}.json" --out "csv=$run/${name}.csv" "$script"
  done
  RUNS+=("$run")
done
bun tools/load/plot.ts "${RUNS[@]}"
