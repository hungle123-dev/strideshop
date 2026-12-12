DROP SCHEMA IF EXISTS perf_res CASCADE; CREATE SCHEMA perf_res;
CREATE TABLE perf_res.reservation (id uuid PRIMARY KEY, order_id uuid NOT NULL UNIQUE, status text NOT NULL, created_at timestamptz NOT NULL, expires_at timestamptz NOT NULL, version bigint NOT NULL DEFAULT 0);
-- 500k finished holds over ~1 year, 300 active (200 still valid, 100 past expiry)
INSERT INTO perf_res.reservation SELECT gen_random_uuid(), gen_random_uuid(), CASE WHEN g % 3 = 0 THEN 'RELEASED' ELSE 'COMMITTED' END, now() - (g || ' minutes')::interval, now() - (g || ' minutes')::interval + interval '15 minutes' FROM generate_series(20, 500019) g;
INSERT INTO perf_res.reservation SELECT gen_random_uuid(), gen_random_uuid(), 'ACTIVE', now() - interval '20 minutes' + (g || ' seconds')::interval, now() - interval '5 minutes' + (g * 6 || ' seconds')::interval, 0 FROM generate_series(1, 300) g;
VACUUM ANALYZE perf_res.reservation;
\echo === BEFORE
EXPLAIN (ANALYZE, BUFFERS) SELECT id FROM perf_res.reservation WHERE status = 'ACTIVE' AND expires_at <= now() ORDER BY expires_at LIMIT 100 FOR UPDATE SKIP LOCKED;
CREATE INDEX ix_reservation_active_expiry ON perf_res.reservation (expires_at) WHERE status = 'ACTIVE';
ANALYZE perf_res.reservation;
\echo === AFTER
EXPLAIN (ANALYZE, BUFFERS) SELECT id FROM perf_res.reservation WHERE status = 'ACTIVE' AND expires_at <= now() ORDER BY expires_at LIMIT 100 FOR UPDATE SKIP LOCKED;
-- ORD-07: the query OverdueHoldsJdbcAdapter actually runs (no row lock, batch of 50, generic plan)
PREPARE overdue(timestamptz, int) AS SELECT order_id FROM perf_res.reservation WHERE status = 'ACTIVE' AND expires_at <= $1 ORDER BY expires_at LIMIT $2;
SET plan_cache_mode = force_generic_plan;
\echo === ORD-07 ADAPTER QUERY
EXPLAIN (ANALYZE, BUFFERS) EXECUTE overdue(now(), 50);
RESET plan_cache_mode;
-- REV-02: holds the job could not close are deferred (expiry_check_after). 100 more overdue holds,
-- the oldest ones, all deferred past now: without the filter they would fill every batch first.
ALTER TABLE perf_res.reservation ADD COLUMN expiry_check_after timestamptz;
INSERT INTO perf_res.reservation SELECT gen_random_uuid(), gen_random_uuid(), 'ACTIVE', now() - interval '2 hours', now() - interval '100 minutes' + (g || ' seconds')::interval, 0, now() + interval '5 minutes' FROM generate_series(1, 100) g;
ANALYZE perf_res.reservation;
PREPARE overdue_deferred(timestamptz, int) AS SELECT order_id FROM perf_res.reservation WHERE status = 'ACTIVE' AND expires_at <= $1 AND (expiry_check_after IS NULL OR expiry_check_after <= $1) ORDER BY expires_at LIMIT $2;
SET plan_cache_mode = force_generic_plan;
\echo === REV-02 WITH 100 DEFERRED HOLDS
EXPLAIN (ANALYZE, BUFFERS) EXECUTE overdue_deferred(now(), 50);
RESET plan_cache_mode;
SELECT pg_size_pretty(pg_relation_size('perf_res.ix_reservation_active_expiry')) AS index_size;
DROP SCHEMA perf_res CASCADE;
