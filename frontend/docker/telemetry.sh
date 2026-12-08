#!/bin/sh
# OBS-pipeline: the client's telemetry goes through this server, so one image serves every
# installation. With VERA_OTEL_UPSTREAM (the collector's OTLP/HTTP base URL) the client learns
# the endpoint /otel from /telemetry.json and its traces are passed on; without it, the client
# learns there is none and records nothing. VERA_OTEL_KEY, the collector's ingestion key, is added
# here, so it never reaches the browser.
#
# OBS-streams (Access): with VERA_OTEL_ACCESS (host:port of the access collector's OTLP/gRPC,
# files/web-otel.yaml in the chart) the server records a span per request through nginx's
# OpenTelemetry module, the route being its location, and passes the trace on to the API.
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
    otel_trace off;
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

access="${VERA_OTEL_ACCESS:-}"
access_out=/etc/nginx/conf.d/00-vera-access.conf
if [ -n "$access" ]; then
    case "$access" in
        *[!A-Za-z0-9.:_-]*) echo "VERA_OTEL_ACCESS is host:port" >&2; exit 1 ;;
    esac
    sample_ratio="${VERA_OTEL_SAMPLE_RATIO:-0.1}"
    if ! awk -v ratio="$sample_ratio" 'BEGIN { exit !(ratio ~ /^[0-9]+([.][0-9]+)?$/ && ratio >= 0 && ratio <= 1) }'; then
        echo "VERA_OTEL_SAMPLE_RATIO must be a number from 0 to 1" >&2
        exit 1
    fi
    sample_percent=$(awk -v ratio="$sample_ratio" 'BEGIN { printf "%g", ratio * 100 }')
    if awk -v ratio="$sample_ratio" 'BEGIN { exit !(ratio == 1) }'; then
        sample_rule='* on;'
    elif awk -v ratio="$sample_ratio" 'BEGIN { exit !(ratio == 0) }'; then
        sample_rule='* off;'
    else
        sample_rule="${sample_percent}% on; * off;"
    fi
    cat > "$access_out" <<EOF
otel_exporter {
    endpoint $access;
}
otel_service_name vera-web;
map \$http_traceparent \$vera_otel_parent_sampled {
    ~-01$ on;
    default off;
}
map \$vera_otel_parent_sampled\$vera_otel_sample \$vera_otel_trace {
    ~^on on;
    default \$vera_otel_sample;
}
split_clients "\$request_id" \$vera_otel_sample { $sample_rule }
otel_trace \$vera_otel_trace;
otel_trace_context propagate;
EOF
else
    rm -f "$access_out"
fi
