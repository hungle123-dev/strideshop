DROP SCHEMA IF EXISTS perf_refund CASCADE; CREATE SCHEMA perf_refund;
CREATE TABLE perf_refund.payment (id uuid PRIMARY KEY, order_id uuid NOT NULL UNIQUE, order_number text NOT NULL, currency char(3) NOT NULL, amount bigint NOT NULL, status text NOT NULL, paid_ref text, refund_requested_at timestamptz, created_at timestamptz NOT NULL, updated_at timestamptz NOT NULL, version bigint NOT NULL DEFAULT 0);
-- 500k payments over ~1 year (1 card order a minute): 3/4 PAID, 1/5 CLOSED (expired, superseded),
-- 1/20 REFUNDED (cancelled after paying, refund done: refund_requested_at stays set)
INSERT INTO perf_refund.payment SELECT gen_random_uuid(), gen_random_uuid(), 'SS-2026-' || lpad(g::text, 6, '0'), 'VND', 930000,
  CASE WHEN g % 20 = 0 THEN 'REFUNDED' WHEN g % 5 = 0 THEN 'CLOSED' ELSE 'PAID' END,
  CASE WHEN g % 5 = 0 AND g % 20 <> 0 THEN NULL ELSE 'pi_' || g END,
  CASE WHEN g % 20 = 0 THEN now() - (g || ' minutes')::interval + interval '1 hour' END,
  now() - (g || ' minutes')::interval, now() - (g || ' minutes')::interval
FROM generate_series(100, 500099) g;
-- ORD-09: 20 refunds still owed (provider down when cancelling), the last 20 minutes
INSERT INTO perf_refund.payment SELECT gen_random_uuid(), gen_random_uuid(), 'SS-2026-9' || lpad(g::text, 5, '0'), 'VND', 930000, 'PAID', 'pi_owed_' || g, now() - (g || ' minutes')::interval, now() - interval '2 hours', now() - (g || ' minutes')::interval FROM generate_series(1, 20) g;
VACUUM ANALYZE perf_refund.payment;
-- the query PendingRefundsJdbcAdapter runs, as a prepared statement (generic plan)
PREPARE pending(int) AS SELECT order_id FROM perf_refund.payment WHERE status = 'PAID' AND refund_requested_at IS NOT NULL ORDER BY refund_requested_at LIMIT $1;
SET plan_cache_mode = force_generic_plan;
\echo === BEFORE
EXPLAIN (ANALYZE, BUFFERS) EXECUTE pending(50);
DEALLOCATE pending;
CREATE INDEX ix_payment_refund_pending ON perf_refund.payment (refund_requested_at) WHERE status = 'PAID' AND refund_requested_at IS NOT NULL;
ANALYZE perf_refund.payment;
PREPARE pending(int) AS SELECT order_id FROM perf_refund.payment WHERE status = 'PAID' AND refund_requested_at IS NOT NULL ORDER BY refund_requested_at LIMIT $1;
\echo === AFTER
EXPLAIN (ANALYZE, BUFFERS) EXECUTE pending(50);
-- nothing owed: the usual case, every minute
UPDATE perf_refund.payment SET status = 'REFUNDED' WHERE paid_ref LIKE 'pi_owed_%';
ANALYZE perf_refund.payment;
\echo === AFTER, NOTHING OWED
EXPLAIN (ANALYZE, BUFFERS) EXECUTE pending(50);
RESET plan_cache_mode;
SELECT pg_size_pretty(pg_relation_size('perf_refund.ix_payment_refund_pending')) AS index_size;
DROP SCHEMA perf_refund CASCADE;
