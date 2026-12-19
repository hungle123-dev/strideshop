-- PAY-01 (TD-23): the job query with the backoff filter, same data as refund-retry.sql plus V33 columns
DROP SCHEMA IF EXISTS perf_refund CASCADE; CREATE SCHEMA perf_refund;
CREATE TABLE perf_refund.payment (id uuid PRIMARY KEY, order_id uuid NOT NULL UNIQUE, order_number text NOT NULL, currency char(3) NOT NULL, amount bigint NOT NULL, status text NOT NULL, paid_ref text, refund_requested_at timestamptz, refund_failures int NOT NULL DEFAULT 0, refund_retry_after timestamptz, created_at timestamptz NOT NULL, updated_at timestamptz NOT NULL, version bigint NOT NULL DEFAULT 0);
INSERT INTO perf_refund.payment (id, order_id, order_number, currency, amount, status, paid_ref, refund_requested_at, created_at, updated_at) SELECT gen_random_uuid(), gen_random_uuid(), 'SS-2026-' || lpad(g::text, 6, '0'), 'VND', 930000,
  CASE WHEN g % 20 = 0 THEN 'REFUNDED' WHEN g % 5 = 0 THEN 'CLOSED' ELSE 'PAID' END,
  CASE WHEN g % 5 = 0 AND g % 20 <> 0 THEN NULL ELSE 'pi_' || g END,
  CASE WHEN g % 20 = 0 THEN now() - (g || ' minutes')::interval + interval '1 hour' END,
  now() - (g || ' minutes')::interval, now() - (g || ' minutes')::interval
FROM generate_series(100, 500099) g;
-- 60 refunds failing for hours, postponed to tomorrow; behind them 1 refund that is due
INSERT INTO perf_refund.payment (id, order_id, order_number, currency, amount, status, paid_ref, refund_requested_at, refund_failures, refund_retry_after, created_at, updated_at) SELECT gen_random_uuid(), gen_random_uuid(), 'SS-2026-9' || lpad(g::text, 5, '0'), 'VND', 930000, 'PAID', 'pi_stuck_' || g, now() - interval '3 hours' + (g || ' seconds')::interval, 6, now() + interval '1 day', now() - interval '4 hours', now() FROM generate_series(1, 60) g;
INSERT INTO perf_refund.payment (id, order_id, order_number, currency, amount, status, paid_ref, refund_requested_at, created_at, updated_at) VALUES (gen_random_uuid(), gen_random_uuid(), 'SS-2026-999999', 'VND', 930000, 'PAID', 'pi_due', now() - interval '1 hour', now() - interval '2 hours', now());
CREATE INDEX ix_payment_refund_pending ON perf_refund.payment (refund_requested_at) WHERE status = 'PAID' AND refund_requested_at IS NOT NULL;
VACUUM ANALYZE perf_refund.payment;
SET plan_cache_mode = force_generic_plan;
PREPARE due(timestamptz, int) AS SELECT order_id, refund_failures FROM perf_refund.payment WHERE status = 'PAID' AND refund_requested_at IS NOT NULL AND (refund_retry_after IS NULL OR refund_retry_after <= $1) ORDER BY refund_requested_at LIMIT $2;
\echo === 60 POSTPONED, 1 DUE
EXPLAIN (ANALYZE, BUFFERS) EXECUTE due(now(), 50);
EXECUTE due(now(), 50);
-- nothing owed: the usual case, every minute
UPDATE perf_refund.payment SET status = 'REFUNDED' WHERE paid_ref LIKE 'pi_stuck_%' OR paid_ref = 'pi_due';
ANALYZE perf_refund.payment;
\echo === NOTHING OWED
EXPLAIN (ANALYZE, BUFFERS) EXECUTE due(now(), 50);
RESET plan_cache_mode;
DROP SCHEMA perf_refund CASCADE;
