#!/usr/bin/env bash
set -euo pipefail

chart=deploy/helm/vera
# The chart has no dependencies: Helm would install any chart left in charts/ (such as an old
# ClickStack from `helm dependency build`) whatever Chart.yaml says.
if [ -e "$chart/charts" ]; then
  echo "$chart/charts must not exist: remove it (a leftover from helm dependency build)" >&2
  exit 1
fi
common=(--set vera.publicUrl=https://v.example --set vera.existingSecret=x)
helm lint "$chart" "${common[@]}"
helm lint "$chart" "${common[@]}" --set observability.enabled=false
if helm lint "$chart" --set vera.publicUrl=https://v.example \
  --set-string vera.secret.firstAdminPassword=123456789012 \
  --set vera.secret.firstAdminEmail=a@b.cz >/dev/null 2>&1; then
  echo "expected missing ClickHouse password to fail schema validation" >&2
  exit 1
fi
helm lint "$chart" --set vera.publicUrl=https://v.example \
  --set-string vera.secret.firstAdminPassword=123456789012 \
  --set vera.secret.firstAdminEmail=a@b.cz \
  --set-string vera.secret.clickhousePassword=1234567890123456
helm lint "$chart" "${common[@]}" \
  --set observability.hyperdx.ingress.enabled=true \
  --set observability.hyperdx.ingress.host=hdx.example \
  --set observability.hyperdx.frontendUrl=https://hdx.example
if helm lint "$chart" "${common[@]}" \
  --set observability.hyperdx.ingress.enabled=true \
  --set observability.hyperdx.ingress.host=hdx.example >/dev/null 2>&1; then
  echo "expected HyperDX ingress without frontendUrl to fail schema validation" >&2
  exit 1
fi

rendered=$(helm template vera "$chart" "${common[@]}")
if grep -E '^  name: vera-clickstack|^  name: clickstack' <<<"$rendered"; then
  echo "ClickStack chart resources remain in rendered names" >&2
  exit 1
fi
for name in clickhouse mongodb hyperdx otel-collector; do
  grep -q "name: vera-$name" <<<"$rendered"
done
grep -q 'resources:' <<<"$rendered"
grep -q 'subPath: clickhouse.xml' <<<"$rendered"
grep -q 'subPath: clickhouse-logger.xml' <<<"$rendered"
grep -q 'subPath: clickhouse-system-logs.xml' <<<"$rendered"
grep -A5 'name: CLICKHOUSE_PASSWORD' <<<"$rendered" | grep -q 'secretKeyRef:'
off=$(helm template vera "$chart" "${common[@]}" --set observability.enabled=false)
if grep -E 'vera-(clickhouse|mongodb|hyperdx|otel-collector)' <<<"$off"; then
  echo "observability-disabled chart rendered an observability component" >&2
  exit 1
fi
helm template vera "$chart" "${common[@]}" \
  --set observability.hyperdx.ingress.enabled=true \
  --set observability.hyperdx.ingress.host=hdx.example \
  --set observability.hyperdx.frontendUrl=https://hdx.example >/dev/null
