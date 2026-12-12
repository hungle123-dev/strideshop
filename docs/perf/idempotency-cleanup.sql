DROP SCHEMA IF EXISTS perf_idem CASCADE; CREATE SCHEMA perf_idem;
-- Same columns as common.idempotency_key (V7, V8): the stored response makes rows ~1 kB wide.
CREATE TABLE perf_idem.idempotency_key (idempotency_key uuid NOT NULL, endpoint text NOT NULL, request_hash text NOT NULL, status text NOT NULL, response_status int, response_content_type text, response_location text, response_body text, response_set_cookie text[], created_at timestamptz NOT NULL, completed_at timestamptz, PRIMARY KEY (idempotency_key, endpoint));
-- The job runs hourly, so the table never holds much more than 25 h of keys.
-- Busy shop: 2,000 checkouts an hour → 50,000 keys, the oldest hour (2,000) past 24 h.
INSERT INTO perf_idem.idempotency_key SELECT gen_random_uuid(), 'POST /api/v1/checkout/orders', md5(g::text) || md5(g::text), 'DONE', 201, 'application/json', '/api/v1/checkout/orders/SS-2026-' || lpad(g::text, 6, '0'), repeat('x', 900), ARRAY['order_access=abc; Path=/; HttpOnly'], now() - (g * 1.8 || ' seconds')::interval, now() - (g * 1.8 || ' seconds')::interval FROM generate_series(1, 50000) g;
VACUUM ANALYZE perf_idem.idempotency_key;
\echo === WITHOUT INDEX
BEGIN;
EXPLAIN (ANALYZE, BUFFERS) DELETE FROM perf_idem.idempotency_key WHERE created_at < now() - interval '24 hours';
ROLLBACK;
CREATE INDEX ix_idem_created ON perf_idem.idempotency_key (created_at);
ANALYZE perf_idem.idempotency_key;
\echo === WITH INDEX ON created_at
BEGIN;
EXPLAIN (ANALYZE, BUFFERS) DELETE FROM perf_idem.idempotency_key WHERE created_at < now() - interval '24 hours';
ROLLBACK;
SELECT pg_size_pretty(pg_relation_size('perf_idem.ix_idem_created')) AS index_size, pg_size_pretty(pg_total_relation_size('perf_idem.idempotency_key')) AS table_size;
DROP SCHEMA perf_idem CASCADE;
