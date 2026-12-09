-- OBS-retention; OBS-audit-delivery. The collector's own tables keep 30 days; these keep longer.
-- Run after the collector has made otel_logs and otel_traces; safe to run again.

-- Audit records in their own table, with no expiry.
CREATE TABLE IF NOT EXISTS default.vera_audit AS default.otel_logs
ENGINE = MergeTree PARTITION BY toYYYYMM(TimestampTime)
PRIMARY KEY (ServiceName, TimestampTime) ORDER BY (ServiceName, TimestampTime, Timestamp);

CREATE MATERIALIZED VIEW IF NOT EXISTS default.vera_audit_mv TO default.vera_audit AS
SELECT * FROM default.otel_logs WHERE LogAttributes['vera.stream'] = 'audit';

-- Audit records written before the view existed; a second run finds none older than those kept.
INSERT INTO default.vera_audit SELECT * FROM default.otel_logs
WHERE LogAttributes['vera.stream'] = 'audit'
  AND Timestamp < (SELECT if(count() = 0, now64(9), min(Timestamp)) FROM default.vera_audit);

-- Access requests, kept 90 days.
CREATE TABLE IF NOT EXISTS default.vera_access AS default.otel_logs
ENGINE = MergeTree PARTITION BY toYYYYMM(TimestampTime)
PRIMARY KEY (ServiceName, TimestampTime) ORDER BY (ServiceName, TimestampTime, Timestamp)
TTL toDateTime(TimestampTime) + INTERVAL 90 DAY;

CREATE MATERIALIZED VIEW IF NOT EXISTS default.vera_access_mv TO default.vera_access AS
SELECT * FROM default.otel_logs WHERE ServiceName = 'vera-web';

INSERT INTO default.vera_access SELECT * FROM default.otel_logs
WHERE ServiceName = 'vera-web'
  AND Timestamp < (SELECT if(count() = 0, now64(9), min(Timestamp)) FROM default.vera_access);

-- Client usage (page views and acts) kept 13 months.
CREATE TABLE IF NOT EXISTS default.vera_client_usage AS default.otel_traces
ENGINE = MergeTree PARTITION BY toYYYYMM(Timestamp)
ORDER BY (ServiceName, SpanName, toDateTime(Timestamp))
TTL toDateTime(Timestamp) + INTERVAL 13 MONTH;

CREATE MATERIALIZED VIEW IF NOT EXISTS default.vera_client_usage_mv TO default.vera_client_usage AS
SELECT * FROM default.otel_traces
WHERE ServiceName = 'vera-client' AND SpanName IN ('page view', 'act');

-- Then only its daily counts per route and act, kept for ever.
CREATE TABLE IF NOT EXISTS default.vera_client_usage_daily (
    Day Date,
    SpanName LowCardinality(String),
    Route LowCardinality(String),
    Act LowCardinality(String),
    Outcome LowCardinality(String),
    Count UInt64
) ENGINE = SummingMergeTree ORDER BY (Day, SpanName, Route, Act, Outcome);

CREATE MATERIALIZED VIEW IF NOT EXISTS default.vera_client_usage_daily_mv TO default.vera_client_usage_daily AS
SELECT toDate(Timestamp) AS Day, SpanName,
       SpanAttributes['vera.route'] AS Route, SpanAttributes['vera.act'] AS Act,
       SpanAttributes['vera.outcome'] AS Outcome, count() AS Count
FROM default.otel_traces
WHERE ServiceName = 'vera-client' AND SpanName IN ('page view', 'act')
GROUP BY Day, SpanName, Route, Act, Outcome;
