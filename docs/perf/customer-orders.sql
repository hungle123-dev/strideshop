DROP SCHEMA IF EXISTS perf_hist CASCADE; CREATE SCHEMA perf_hist;
-- Same width as ordering.orders and ordering.order_line: the columns a real row carries.
CREATE TABLE perf_hist.orders (id uuid PRIMARY KEY, order_number text NOT NULL UNIQUE, customer_id uuid, cart_id uuid, email text NOT NULL, ship_full_name text NOT NULL, ship_phone text NOT NULL, ship_line1 text NOT NULL, ship_province text NOT NULL, currency char(3) NOT NULL, subtotal bigint NOT NULL, shipping_fee bigint NOT NULL, total bigint NOT NULL, payment_method text NOT NULL, status text NOT NULL, placed_at timestamptz NOT NULL, version bigint NOT NULL DEFAULT 0);
CREATE TABLE perf_hist.order_line (order_id uuid NOT NULL, position int NOT NULL, sku_id uuid NOT NULL, product_name text NOT NULL, color_name text NOT NULL, size_label text NOT NULL, image_url text NOT NULL, unit_price bigint NOT NULL, quantity int NOT NULL, PRIMARY KEY (order_id, position));
-- 500k orders over ~1 year: half by guests, half spread over 25k accounts (~10 each)
INSERT INTO perf_hist.orders SELECT gen_random_uuid(), 'SS-2026-' || lpad(g::text, 6, '0'), CASE WHEN g % 2 = 0 THEN md5('c' || (g / 2) % 25000)::uuid END, gen_random_uuid(), 'guest' || g || '@example.com', 'Nguyen Van A', '0900000000', '1 Duong ABC', 'Ha Noi', 'VND', 900000, 30000, 930000, 'COD', 'DELIVERED', now() - (g || ' minutes')::interval FROM generate_series(1, 500000) g;
-- one shopper far above the average: 300 orders
UPDATE perf_hist.orders SET customer_id = md5('heavy')::uuid WHERE order_number IN (SELECT 'SS-2026-' || lpad((g * 1501)::text, 6, '0') FROM generate_series(1, 300) g);
INSERT INTO perf_hist.order_line SELECT o.id, p, gen_random_uuid(), 'Evo Runner', 'Midnight Black', '42', 'https://cdn.example/EVO1/1.webp', 450000, 1 FROM perf_hist.orders o CROSS JOIN generate_series(0, 1) p;
VACUUM ANALYZE perf_hist.orders; VACUUM ANALYZE perf_hist.order_line;
-- the query of OrderHistoryJdbcAdapter: $1 account, $2 page size, $3 offset
PREPARE page(uuid, int, int) AS
SELECT o.order_number, o.status, o.payment_method, o.placed_at, o.total, o.currency, first.product_name, first.image_url,
       (SELECT sum(l.quantity) FROM perf_hist.order_line l WHERE l.order_id = o.id) AS total_quantity
FROM perf_hist.orders o JOIN perf_hist.order_line first ON first.order_id = o.id AND first.position = 0
WHERE o.customer_id = $1 ORDER BY o.placed_at DESC, o.order_number DESC LIMIT $2 OFFSET $3;
PREPARE total(uuid) AS SELECT count(*) FROM perf_hist.orders WHERE customer_id = $1;
\echo === BEFORE: page 1, ordinary account
EXPLAIN (ANALYZE, BUFFERS) EXECUTE page(md5('c7')::uuid, 10, 0);
\echo === BEFORE: count
EXPLAIN (ANALYZE, BUFFERS) EXECUTE total(md5('c7')::uuid);
CREATE INDEX ix_orders_customer_placed_at ON perf_hist.orders (customer_id, placed_at DESC) WHERE customer_id IS NOT NULL;
VACUUM ANALYZE perf_hist.orders;
\echo === AFTER: page 1, ordinary account
EXPLAIN (ANALYZE, BUFFERS) EXECUTE page(md5('c7')::uuid, 10, 0);
\echo === AFTER: count
EXPLAIN (ANALYZE, BUFFERS) EXECUTE total(md5('c7')::uuid);
\echo === AFTER: page 1, account with 300 orders
EXPLAIN (ANALYZE, BUFFERS) EXECUTE page(md5('heavy')::uuid, 10, 0);
\echo === AFTER: last page, account with 300 orders
EXPLAIN (ANALYZE, BUFFERS) EXECUTE page(md5('heavy')::uuid, 10, 290);
-- a server-side prepared statement may switch to a generic plan: the partial index must still match
\echo === AFTER: generic plan
SET plan_cache_mode = force_generic_plan;
EXPLAIN (ANALYZE, BUFFERS) EXECUTE page(md5('c7')::uuid, 10, 0);
RESET plan_cache_mode;
SELECT pg_size_pretty(pg_relation_size('perf_hist.ix_orders_customer_placed_at')) AS index_size;
CREATE INDEX full_index ON perf_hist.orders (customer_id, placed_at DESC);
SELECT pg_size_pretty(pg_relation_size('perf_hist.full_index')) AS index_size_with_guest_orders;
DROP SCHEMA perf_hist CASCADE;
