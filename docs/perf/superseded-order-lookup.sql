DROP SCHEMA IF EXISTS perf_ord CASCADE; CREATE SCHEMA perf_ord;
-- Same width as ordering.orders: the address, money and status columns a real row carries.
CREATE TABLE perf_ord.orders (id uuid PRIMARY KEY, order_number text NOT NULL UNIQUE, cart_id uuid, email text NOT NULL, ship_full_name text NOT NULL, ship_phone text NOT NULL, ship_line1 text NOT NULL, ship_province text NOT NULL, currency char(3) NOT NULL, subtotal bigint NOT NULL, shipping_fee bigint NOT NULL, total bigint NOT NULL, payment_method text NOT NULL, status text NOT NULL, placed_at timestamptz NOT NULL, version bigint NOT NULL DEFAULT 0);
-- 500k finished orders over ~1 year (1 per minute), then 300 card orders still waiting for payment
INSERT INTO perf_ord.orders SELECT gen_random_uuid(), 'SS-2026-' || lpad(g::text, 6, '0'), gen_random_uuid(), 'guest' || g || '@example.com', 'Nguyen Van A', '0900000000', '1 Duong ABC', 'Ha Noi', 'VND', 900000, 30000, 930000, CASE WHEN g % 2 = 0 THEN 'CARD' ELSE 'COD' END, (ARRAY['PAID', 'CONFIRMED_COD', 'DELIVERED', 'EXPIRED', 'CANCELLED'])[1 + g % 5], now() - (g || ' minutes')::interval FROM generate_series(20, 500019) g;
INSERT INTO perf_ord.orders SELECT gen_random_uuid(), 'SS-2027-' || lpad(g::text, 6, '0'), gen_random_uuid(), 'guest@example.com', 'Nguyen Van A', '0900000000', '1 Duong ABC', 'Ha Noi', 'VND', 900000, 30000, 930000, 'CARD', 'PENDING_PAYMENT', now() - (g || ' seconds')::interval FROM generate_series(1, 300) g;
VACUUM ANALYZE perf_ord.orders;
-- the cart of one waiting order: what PlaceOrderService looks up before placing again (BD-09)
SELECT cart_id AS pending_cart FROM perf_ord.orders WHERE status = 'PENDING_PAYMENT' LIMIT 1 \gset
PREPARE pending(uuid, text) AS SELECT * FROM perf_ord.orders WHERE cart_id = $1 AND status = $2;
\echo === BEFORE
EXPLAIN (ANALYZE, BUFFERS) EXECUTE pending(:'pending_cart', 'PENDING_PAYMENT');
-- REV-02: UNIQUE, so two placings from one cart at once cannot both wait for payment
CREATE UNIQUE INDEX uk_orders_pending_cart ON perf_ord.orders (cart_id) WHERE status = 'PENDING_PAYMENT';
ANALYZE perf_ord.orders;
DEALLOCATE pending;
PREPARE pending(uuid, text) AS SELECT * FROM perf_ord.orders WHERE cart_id = $1 AND status = $2;
\echo === AFTER
EXPLAIN (ANALYZE, BUFFERS) EXECUTE pending(:'pending_cart', 'PENDING_PAYMENT');
-- a cart with no waiting order (the usual case: first checkout)
EXPLAIN (ANALYZE, BUFFERS) EXECUTE pending(gen_random_uuid(), 'PENDING_PAYMENT');
-- generic plan (what a server-side prepared statement may switch to): status as a parameter
-- cannot prove the index predicate, so the repository puts the status in the SQL text
\echo === GENERIC PLAN, status as a parameter
SET plan_cache_mode = force_generic_plan;
EXPLAIN (ANALYZE, BUFFERS) EXECUTE pending(:'pending_cart', 'PENDING_PAYMENT');
PREPARE pending_literal(uuid) AS SELECT * FROM perf_ord.orders WHERE cart_id = $1 AND status = 'PENDING_PAYMENT';
\echo === GENERIC PLAN, status in the SQL text
EXPLAIN (ANALYZE, BUFFERS) EXECUTE pending_literal(:'pending_cart');
RESET plan_cache_mode;
SELECT pg_size_pretty(pg_relation_size('perf_ord.uk_orders_pending_cart')) AS index_size;
DROP SCHEMA perf_ord CASCADE;
