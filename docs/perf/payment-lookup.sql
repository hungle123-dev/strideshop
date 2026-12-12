DROP SCHEMA IF EXISTS perf_pay CASCADE; CREATE SCHEMA perf_pay;
CREATE TABLE perf_pay.payment (id uuid PRIMARY KEY, order_id uuid NOT NULL, order_number text NOT NULL, currency char(3) NOT NULL, amount bigint NOT NULL, status text NOT NULL, paid_ref text, created_at timestamptz NOT NULL, updated_at timestamptz NOT NULL, version bigint NOT NULL DEFAULT 0);
CREATE TABLE perf_pay.payment_attempt (id uuid PRIMARY KEY, payment_id uuid NOT NULL REFERENCES perf_pay.payment (id) ON DELETE CASCADE, position int NOT NULL, provider text NOT NULL, provider_ref text NOT NULL, status text NOT NULL, created_at timestamptz NOT NULL, updated_at timestamptz NOT NULL);
-- 500k card payments over ~1 year (1 a minute); every 4th has a second attempt (first one expired)
INSERT INTO perf_pay.payment SELECT gen_random_uuid(), gen_random_uuid(), 'SS-2026-' || lpad(g::text, 6, '0'), 'VND', 930000, CASE WHEN g % 5 = 0 THEN 'CLOSED' ELSE 'PAID' END, NULL, now() - (g || ' minutes')::interval, now() - (g || ' minutes')::interval FROM generate_series(1, 500000) g;
INSERT INTO perf_pay.payment_attempt SELECT gen_random_uuid(), p.id, 1, 'STRIPE', 'pi_' || md5(p.id::text || '1'), 'CANCELED', p.created_at, p.created_at FROM perf_pay.payment p;
INSERT INTO perf_pay.payment_attempt SELECT gen_random_uuid(), p.id, 2, 'STRIPE', 'pi_' || md5(p.id::text || '2'), 'SUCCEEDED', p.created_at, p.created_at FROM perf_pay.payment p WHERE p.status = 'PAID' AND random() < 0.25;
VACUUM ANALYZE perf_pay.payment; VACUUM ANALYZE perf_pay.payment_attempt;
SELECT provider_ref AS ref FROM perf_pay.payment_attempt ORDER BY id LIMIT 1 \gset
SELECT payment_id AS pid FROM perf_pay.payment_attempt ORDER BY id LIMIT 1 \gset
SELECT order_id AS oid FROM perf_pay.payment ORDER BY id LIMIT 1 \gset
-- the SQL Hibernate sends for PaymentJpaRepository (generic plan, as a JDBC prepared statement)
PREPARE by_ref(text) AS SELECT p.* FROM perf_pay.payment p JOIN perf_pay.payment_attempt a ON p.id = a.payment_id WHERE a.provider_ref = $1;
PREPARE attempts(uuid) AS SELECT * FROM perf_pay.payment_attempt WHERE payment_id = $1 ORDER BY position;
PREPARE by_order(uuid) AS SELECT * FROM perf_pay.payment WHERE order_id = $1;
SET plan_cache_mode = force_generic_plan;
\echo === BEFORE (primary keys only)
EXPLAIN (ANALYZE, BUFFERS) EXECUTE by_ref(:'ref');
EXPLAIN (ANALYZE, BUFFERS) EXECUTE attempts(:'pid');
EXPLAIN (ANALYZE, BUFFERS) EXECUTE by_order(:'oid');
DEALLOCATE ALL;
-- the unique constraints of V14
ALTER TABLE perf_pay.payment ADD CONSTRAINT uk_payment_order UNIQUE (order_id);
ALTER TABLE perf_pay.payment_attempt ADD CONSTRAINT uk_payment_attempt_position UNIQUE (payment_id, position);
ALTER TABLE perf_pay.payment_attempt ADD CONSTRAINT uk_payment_attempt_ref UNIQUE (provider_ref, provider);
ANALYZE perf_pay.payment; ANALYZE perf_pay.payment_attempt;
PREPARE by_ref(text) AS SELECT p.* FROM perf_pay.payment p JOIN perf_pay.payment_attempt a ON p.id = a.payment_id WHERE a.provider_ref = $1;
PREPARE attempts(uuid) AS SELECT * FROM perf_pay.payment_attempt WHERE payment_id = $1 ORDER BY position;
PREPARE by_order(uuid) AS SELECT * FROM perf_pay.payment WHERE order_id = $1;
\echo === AFTER (V14)
EXPLAIN (ANALYZE, BUFFERS) EXECUTE by_ref(:'ref');
EXPLAIN (ANALYZE, BUFFERS) EXECUTE attempts(:'pid');
EXPLAIN (ANALYZE, BUFFERS) EXECUTE by_order(:'oid');
RESET plan_cache_mode;
SELECT pg_size_pretty(pg_relation_size('perf_pay.uk_payment_attempt_ref')) AS ref_index, pg_size_pretty(pg_relation_size('perf_pay.uk_payment_attempt_position')) AS position_index, pg_size_pretty(pg_relation_size('perf_pay.uk_payment_order')) AS order_index, (SELECT count(*) FROM perf_pay.payment_attempt) AS attempts;
DROP SCHEMA perf_pay CASCADE;
