#!/bin/sh
# OBS-retention: waits for the collector's tables, then adds VERA's longer-kept ones (retention.sql).
set -eu
client() { clickhouse-client --host "${CLICKHOUSE_HOST:-clickhouse}" --user "${CLICKHOUSE_USER:-vera}" --password "${CLICKHOUSE_PASSWORD:-}" "$@"; }
until [ "$(client --query "SELECT count() FROM system.tables WHERE database = 'default' AND name IN ('otel_logs', 'otel_traces')" 2>/dev/null || echo 0)" = 2 ]; do
    sleep 5
done
client --multiquery < "${RETENTION_SQL:-/etc/vera/retention.sql}"
echo "VERA retention tables ready"
# Compose keeps it up, so `compose up --wait` does not take a finished container for a failed one.
if [ "${RETENTION_STAY:-0}" = 1 ]; then exec sleep infinity; fi
