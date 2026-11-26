#!/bin/sh
# OBS-pipeline: the client's telemetry goes through this server, so one image serves every
# installation. With VERA_OTEL_UPSTREAM (the collector's OTLP/HTTP base URL) the client learns
# the endpoint /otel from /telemetry.json and its traces are passed on; without it, the client
# learns there is none and records nothing. VERA_OTEL_KEY, the collector's ingestion key, is added
# here, so it never reaches the browser.
set -eu

out=/etc/nginx/vera/telemetry.conf
upstream="${VERA_OTEL_UPSTREAM:-}"
key="${VERA_OTEL_KEY:-}"
authorization=""
if [ -n "$key" ]; then
    case "$key" in
        *[!A-Za-z0-9._-]*) echo "VERA_OTEL_KEY may hold only letters, digits, '.', '_' and '-'" >&2; exit 1 ;;
    esac
    authorization="proxy_set_header Authorization \"$key\";"
fi

if [ -n "$upstream" ]; then
    cat > "$out" <<EOF
location = /telemetry.json {
    default_type application/json;
    add_header Cache-Control "no-cache";
    return 200 '{"endpoint":"/otel"}';
}

location = /otel/v1/traces {
    limit_except POST { deny all; }
    client_max_body_size 1m;
    proxy_pass ${upstream%/}/v1/traces;
    proxy_http_version 1.1;
    $authorization
}
EOF
else
    cat > "$out" <<EOF
location = /telemetry.json {
    default_type application/json;
    add_header Cache-Control "no-cache";
    return 200 '{"endpoint":null}';
}
EOF
fi
