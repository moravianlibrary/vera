#!/usr/bin/env bash
set -eu
set -o pipefail

ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
IMAGE=schemathesis/schemathesis:4.33.2
MODE=${MODE:-quick}
case "$MODE" in
  quick) MAX_EXAMPLES=5 ;;
  long) MAX_EXAMPLES=100 ;;
  *) echo "MODE must be quick or long" >&2; exit 2 ;;
esac

if [ "${BACKEND_PORT:-}" ]; then
  PORT=$BACKEND_PORT
else
  PORT=$(python3 -c 'import socket; s=socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1]); s.close()')
fi
if [ "$PORT" = 8081 ]; then
  echo "Refusing to use backend port 8081; set BACKEND_PORT to another port." >&2
  exit 2
fi

BASE_URL="http://127.0.0.1:$PORT"
API_URL="$BASE_URL/api"
DATE=$(date -u +%F)
OUT="$ROOT/tools/fuzz/out/$DATE"
mkdir -p "$OUT"
STARTED=0
cleanup() {
  if [ "$STARTED" -eq 1 ]; then
    make -C "$ROOT" backend-stop BACKEND_PORT="$PORT"
  fi
}
trap cleanup EXIT INT TERM

if ! curl -fsS "$BASE_URL/actuator/health" >/dev/null 2>&1; then
  STARTED=1
  make -C "$ROOT" backend-bg BACKEND_PORT="$PORT"
fi

USERS='reader 00000001-0000-7000-8000-000000000005
curator 00000001-0000-7000-8000-000000000001
admin 00000001-0000-7000-8000-000000000003'
FUZZ_STATUS=0
# FUZZ_ROLES (e.g. "curator admin") and FUZZ_PATHS (a path regex) narrow a run to what failed before.
INCLUDE=()
if [ "${FUZZ_PATHS:-}" ]; then INCLUDE=(--include-path-regex "$FUZZ_PATHS"); fi
while read -r ROLE USER_ID; do
  [ "$ROLE" ] || continue
  if [ "${FUZZ_ROLES:-}" ] && ! printf ' %s ' $FUZZ_ROLES | grep -q " $ROLE "; then continue; fi
  ROLE_OUT="$OUT/$ROLE"
  mkdir -p "$ROLE_OUT"
  curl -fsS -X POST -H 'Content-Type: application/json' \
    -d '{"seed":"base"}' "$BASE_URL/_engine/reset" > "$ROLE_OUT/reset.json"
  curl -fsS -D "$ROLE_OUT/session-headers.txt" -o "$ROLE_OUT/session.json" \
    -H 'Content-Type: application/json' -d "{\"userId\":\"$USER_ID\"}" \
    "$BASE_URL/_engine/sessions"
  COOKIE=$(sed -n 's/^[Ss]et-[Cc]ookie: \(vera_session=[^;]*\).*/\1/p' "$ROLE_OUT/session-headers.txt" | tr -d '\r' | tail -n 1)
  if [ -z "$COOKIE" ]; then
    echo "Could not obtain the $ROLE session cookie; see $ROLE_OUT/session-headers.txt" >&2
    exit 1
  fi
  echo "Schemathesis $MODE run for $ROLE; results: $ROLE_OUT"
  set +e
  docker run --rm --network host \
    -v "$ROOT:/work:ro" -v "$ROLE_OUT:/results" -w /work \
    "$IMAGE" run contract/openapi.json --url "$API_URL" \
    --header "Cookie: $COOKIE" \
    --checks not_a_server_error,response_schema_conformance,status_code_conformance,content_type_conformance \
    --exclude-path-regex '^/(_engine(/|$)|session/logout$)' "${INCLUDE[@]}" \
    --phases fuzzing --max-examples "$MAX_EXAMPLES" --report html,junit \
    --report-dir /results/report --report-junit-path /results/junit.xml \
    2>&1 | tee "$ROLE_OUT/schemathesis.log"
  RESULT=${PIPESTATUS[0]}
  set -e
  {
    echo "Schemathesis $IMAGE, role $ROLE, mode $MODE"
    echo "Exit status: $RESULT"
    echo
    echo "Failures and reproducing requests (full report: report/index.html; full output: schemathesis.log):"
    if [ "$RESULT" -eq 0 ]; then
      echo "None reported."
    else
      cat "$ROLE_OUT/schemathesis.log"
    fi
  } > "$ROLE_OUT/summary.txt"
  if [ "$RESULT" -ne 0 ]; then
    FUZZ_STATUS=1
    echo "Schemathesis reported findings for $ROLE. Review $ROLE_OUT/summary.txt" >&2
  fi
done <<< "$USERS"

exit "$FUZZ_STATUS"
