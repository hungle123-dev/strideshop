-- WEB-16 / TD-25: the staff order list (StaffOrderJdbcAdapter). Run on a THROWAWAY database that has
-- the ordering schema (see staff-orders.md), never on a dev or live one.
\set ON_ERROR_STOP on
SET TIME ZONE 'UTC';

-- 50,000 orders over a year, one every ~10 minutes. The oldest are finished; only the last two days
-- still wait for staff, as in a shop that keeps up.
INSERT INTO ordering.orders (id, order_number, customer_id, email, ship_full_name, ship_phone,
    ship_line1, ship_province, currency, subtotal, discount, shipping_fee, total, payment_method,
    status, placed_at)
SELECT gen_random_uuid(), 'SS-2026-' || lpad(g::text, 6, '0'),
       CASE WHEN g % 2 = 0 THEN md5('c' || g % 5000)::uuid END,
       'guest' || g || '@example.com', 'Nguyen Van A', '0900000000', '1 Duong ABC', 'Ha Noi', 'VND',
       900000, 0, 30000, 930000, CASE WHEN g % 3 = 0 THEN 'CARD' ELSE 'COD' END,
       CASE
         WHEN g > 49970 THEN CASE WHEN g % 3 = 0 THEN 'PAID' ELSE 'CONFIRMED_COD' END
         WHEN g > 49850 THEN 'PROCESSING'
         WHEN g > 49400 THEN 'SHIPPED'
         WHEN g % 10 = 0 THEN 'CANCELLED'
         WHEN g % 10 = 1 THEN 'EXPIRED'
         ELSE 'DELIVERED'
       END,
       timestamptz '2026-12-16 10:00:00Z' - ((50000 - g) * interval '10 minutes')
FROM generate_series(1, 50000) g;
INSERT INTO ordering.order_line (order_id, position, sku_id, product_name, color_name, size_label,
    image_url, unit_price, quantity)
SELECT o.id, p, gen_random_uuid(), 'Evo Runner', 'Midnight Black', '42',
       '/media/products/x.webp', 450000, 1
FROM ordering.orders o CROSS JOIN generate_series(0, 1) p;
VACUUM ANALYZE ordering.orders;
VACUUM ANALYZE ordering.order_line;

-- OLD: quantities in the same SELECT as LIMIT. NEW: pick the page first, then add up its quantities.
\set old_page 'SELECT o.order_number, o.status, o.payment_method, o.placed_at, o.total, o.currency, o.email, o.ship_full_name, (SELECT sum(l.quantity) FROM ordering.order_line l WHERE l.order_id = o.id) AS total_quantity FROM ordering.orders o'
\set new_page 'SELECT p.*, (SELECT sum(l.quantity) FROM ordering.order_line l WHERE l.order_id = p.id) AS total_quantity FROM (SELECT o.id, o.order_number, o.status, o.payment_method, o.placed_at, o.total, o.currency, o.email, o.ship_full_name FROM ordering.orders o'
\set sorted ' ORDER BY o.placed_at DESC, o.order_number DESC LIMIT 20 OFFSET '
\set new_end ') p ORDER BY p.placed_at DESC, p.order_number DESC'
\set day ' WHERE o.placed_at >= ''2026-12-14T17:00Z'' AND o.placed_at < ''2026-12-15T17:00Z'''

\echo === OLD page 1
EXPLAIN (ANALYZE, BUFFERS) :old_page :sorted 0;
\echo === OLD last page
EXPLAIN (ANALYZE, BUFFERS) :old_page :sorted 49980;
\echo === NEW page 1
EXPLAIN (ANALYZE, BUFFERS) :new_page :sorted 0 :new_end;
\echo === NEW last page
EXPLAIN (ANALYZE, BUFFERS) :new_page :sorted 49980 :new_end;
\echo === NEW status=PROCESSING
EXPLAIN (ANALYZE, BUFFERS) :new_page WHERE o.status = 'PROCESSING' :sorted 0 :new_end;
\echo === NEW one day
EXPLAIN (ANALYZE, BUFFERS) :new_page :day :sorted 0 :new_end;
\echo === count, no filter
EXPLAIN (ANALYZE, BUFFERS) SELECT count(*) FROM ordering.orders o;
\echo === count, status=PROCESSING
EXPLAIN (ANALYZE, BUFFERS) SELECT count(*) FROM ordering.orders o WHERE o.status = 'PROCESSING';

-- is an index worth it?
CREATE INDEX candidate_placed_at ON ordering.orders (placed_at DESC, order_number DESC);
VACUUM ANALYZE ordering.orders;
\echo === NEW + index, page 1
EXPLAIN (ANALYZE, BUFFERS) :new_page :sorted 0 :new_end;
\echo === NEW + index, last page
EXPLAIN (ANALYZE, BUFFERS) :new_page :sorted 49980 :new_end;
\echo === NEW + index, status=PROCESSING
EXPLAIN (ANALYZE, BUFFERS) :new_page WHERE o.status = 'PROCESSING' :sorted 0 :new_end;
SELECT pg_size_pretty(pg_relation_size('ordering.candidate_placed_at')) AS index_size,
       pg_size_pretty(pg_relation_size('ordering.orders')) AS table_size;
