DROP SCHEMA IF EXISTS perf_outbox CASCADE; CREATE SCHEMA perf_outbox;
CREATE TABLE perf_outbox.outbox_event (id uuid PRIMARY KEY, event_type text NOT NULL, payload jsonb NOT NULL, request_id text, created_at timestamptz NOT NULL, attempts int NOT NULL DEFAULT 0, next_attempt_at timestamptz NOT NULL, published_at timestamptz, failed_at timestamptz, last_error text);
-- 200k events already published: 7 days (what the cleanup job keeps) at ~20 events a minute
INSERT INTO perf_outbox.outbox_event SELECT gen_random_uuid(), 'OrderPlacedEvent', jsonb_build_object('eventId', gen_random_uuid(), 'orderId', gen_random_uuid(), 'orderNumber', 'SS-2026-' || lpad(g::text, 6, '0'), 'skuIds', jsonb_build_array(gen_random_uuid(), gen_random_uuid())), gen_random_uuid()::text,
  now() - (g * 3 || ' seconds')::interval, 0, now() - (g * 3 || ' seconds')::interval, now() - (g * 3 || ' seconds')::interval + interval '20 ms'
FROM generate_series(10, 200009) g;
-- 20 waiting
INSERT INTO perf_outbox.outbox_event SELECT gen_random_uuid(), 'OrderPlacedEvent', '{}', NULL, now() - (g || ' seconds')::interval, 0, now() - (g || ' seconds')::interval FROM generate_series(1, 20) g;
VACUUM ANALYZE perf_outbox.outbox_event;
-- the query OutboxStore.lockNextDue runs, as a prepared statement (generic plan)
PREPARE due(timestamptz) AS SELECT id, event_type, payload, request_id, attempts FROM perf_outbox.outbox_event WHERE published_at IS NULL AND failed_at IS NULL AND next_attempt_at <= $1 ORDER BY next_attempt_at LIMIT 1 FOR UPDATE SKIP LOCKED;
SET plan_cache_mode = force_generic_plan;
\echo === BEFORE
EXPLAIN (ANALYZE, BUFFERS) EXECUTE due(now());
DEALLOCATE due;
CREATE INDEX ix_outbox_event_due ON perf_outbox.outbox_event (next_attempt_at) WHERE published_at IS NULL AND failed_at IS NULL;
ANALYZE perf_outbox.outbox_event;
PREPARE due(timestamptz) AS SELECT id, event_type, payload, request_id, attempts FROM perf_outbox.outbox_event WHERE published_at IS NULL AND failed_at IS NULL AND next_attempt_at <= $1 ORDER BY next_attempt_at LIMIT 1 FOR UPDATE SKIP LOCKED;
\echo === AFTER
EXPLAIN (ANALYZE, BUFFERS) EXECUTE due(now());
-- nothing waiting: the usual case, every second
UPDATE perf_outbox.outbox_event SET published_at = now() WHERE published_at IS NULL;
VACUUM ANALYZE perf_outbox.outbox_event;
\echo === AFTER, NOTHING WAITING
EXPLAIN (ANALYZE, BUFFERS) EXECUTE due(now());
RESET plan_cache_mode;
SELECT pg_size_pretty(pg_relation_size('perf_outbox.ix_outbox_event_due')) AS index_size, pg_size_pretty(pg_relation_size('perf_outbox.outbox_event')) AS table_size;
DROP SCHEMA perf_outbox CASCADE;
