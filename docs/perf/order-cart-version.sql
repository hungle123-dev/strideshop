-- ORD-11 (D-10): what uk_orders_cart_version costs an INSERT into ordering.orders. No query reads
-- through this index; it only refuses a second live order of the same cart state.
-- Run: docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/order-cart-version.sql
-- Builds a throwaway schema, measures, drops it.

\timing off
DROP SCHEMA IF EXISTS perf_cartver CASCADE;
CREATE SCHEMA perf_cartver;

-- Only the columns the two indexes and a realistic row width need.
CREATE TABLE perf_cartver.orders (
  id           uuid        NOT NULL DEFAULT gen_random_uuid(),
  order_number text        NOT NULL,
  cart_id      uuid,
  cart_version bigint,
  status       text        NOT NULL,
  email        text        NOT NULL,
  total        bigint      NOT NULL,
  placed_at    timestamptz NOT NULL,
  CONSTRAINT pk_orders PRIMARY KEY (id),
  CONSTRAINT uk_orders_order_number UNIQUE (order_number)
);
CREATE UNIQUE INDEX uk_orders_pending_cart ON perf_cartver.orders (cart_id)
  WHERE status = 'PENDING_PAYMENT';

-- 500,000 orders (~1 year at one a minute), each from its own cart: 85% live, 10% cancelled,
-- 4% expired, 1% still waiting for card payment.
INSERT INTO perf_cartver.orders (order_number, cart_id, cart_version, status, email, total, placed_at)
SELECT 'SS-2026-' || lpad(g::text, 7, '0'),
       gen_random_uuid(),
       (g % 7) + 1,
       CASE WHEN g % 100 < 85 THEN 'DELIVERED'
            WHEN g % 100 < 95 THEN 'CANCELLED'
            WHEN g % 100 < 99 THEN 'EXPIRED'
            ELSE 'PENDING_PAYMENT' END,
       'buyer' || g || '@example.com',
       930000,
       now() - (g || ' minutes')::interval
FROM generate_series(1, 500000) g;
ANALYZE perf_cartver.orders;

\echo '== before: 1,000 new orders in one statement, without uk_orders_cart_version'
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, SUMMARY ON)
INSERT INTO perf_cartver.orders (order_number, cart_id, cart_version, status, email, total, placed_at)
SELECT 'SS-2027-' || lpad(g::text, 7, '0'), gen_random_uuid(), 1, 'CONFIRMED_COD',
       'new' || g || '@example.com', 930000, now()
FROM generate_series(1, 1000) g;
ROLLBACK;

\echo '== before: one order'
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, SUMMARY ON)
INSERT INTO perf_cartver.orders (order_number, cart_id, cart_version, status, email, total, placed_at)
VALUES ('SS-2027-9999999', gen_random_uuid(), 1, 'CONFIRMED_COD', 'one@example.com', 930000, now());
ROLLBACK;

CREATE UNIQUE INDEX uk_orders_cart_version ON perf_cartver.orders (cart_id, cart_version)
  WHERE status NOT IN ('CANCELLED', 'EXPIRED');
ANALYZE perf_cartver.orders;

\echo '== after: 1,000 new orders in one statement, with uk_orders_cart_version'
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, SUMMARY ON)
INSERT INTO perf_cartver.orders (order_number, cart_id, cart_version, status, email, total, placed_at)
SELECT 'SS-2027-' || lpad(g::text, 7, '0'), gen_random_uuid(), 1, 'CONFIRMED_COD',
       'new' || g || '@example.com', 930000, now()
FROM generate_series(1, 1000) g;
ROLLBACK;

\echo '== after: one order'
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF, SUMMARY ON)
INSERT INTO perf_cartver.orders (order_number, cart_id, cart_version, status, email, total, placed_at)
VALUES ('SS-2027-9999999', gen_random_uuid(), 1, 'CONFIRMED_COD', 'one@example.com', 930000, now());
ROLLBACK;

\echo '== sizes'
SELECT c.relname, pg_size_pretty(pg_relation_size(c.oid)) AS size
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'perf_cartver'
ORDER BY c.relname;

DROP SCHEMA perf_cartver CASCADE;
