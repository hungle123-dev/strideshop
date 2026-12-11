-- PLP queries measured in docs/perf/plp-query.md (CAT-07). Same SQL as ProductListingJdbcAdapter,
-- with literal values. Q3-Q7 show only the inner "page" query: the outer part costs the same
-- 48-row lookups as in Q1. Run: docker exec -i <postgres> psql -U app -d strideshop < docs/perf/plp-query.sql
\pset pager off
ANALYZE;

\echo '=== Q1 category subtree (men-shoes), newest, page 0 (page ids first, then details)'
EXPLAIN (ANALYZE, BUFFERS)
WITH page AS (
  SELECT c.id
  FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
  WHERE p.status = 'PUBLISHED'
    AND p.category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes'
                          WHERE d.path = r.path OR d.path LIKE r.path || '/%')
  ORDER BY p.released_at DESC, c.id LIMIT 48 OFFSET 0)
SELECT c.code, p.slug, p.name, p.line, p.gender, c.list_price, c.sale_price, c.currency,
       (SELECT i.url FROM catalog.colorway_image i WHERE i.colorway_id = c.id AND i.position = 0) AS image_url,
       (SELECT count(*) FROM catalog.colorway o WHERE o.product_id = p.id) AS color_count,
       ARRAY(SELECT b.badge FROM catalog.colorway_badge b WHERE b.colorway_id = c.id) AS badges,
       p.released_at > now() - interval '30 days' AS is_new, p.avg_rating, p.review_count,
       NOT EXISTS (SELECT 1 FROM catalog.sku s JOIN inventory.stock_item st ON st.sku_id = s.id
                   WHERE s.colorway_id = c.id AND st.on_hand - st.reserved > 0) AS sold_out
FROM page JOIN catalog.colorway c ON c.id = page.id JOIN catalog.product p ON p.id = c.product_id
ORDER BY p.released_at DESC, c.id;

\echo '=== Q1-count'
EXPLAIN (ANALYZE, BUFFERS)
SELECT count(*) FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED'
  AND p.category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes'
                        WHERE d.path = r.path OR d.path LIKE r.path || '/%');

\echo '=== Q2 gender + color OR + price range, price_asc (page ids first, then details)'
EXPLAIN (ANALYZE, BUFFERS)
WITH page AS (
  SELECT c.id
  FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
  WHERE p.status = 'PUBLISHED' AND p.gender IN ('MEN')
    AND c.color_families && CAST(ARRAY['black','white'] AS text[])
    AND COALESCE(c.sale_price, c.list_price) >= 1000000 AND COALESCE(c.sale_price, c.list_price) <= 3000000
  ORDER BY COALESCE(c.sale_price, c.list_price) ASC, c.id LIMIT 48 OFFSET 0)
SELECT c.code, p.slug, c.list_price, c.sale_price,
       NOT EXISTS (SELECT 1 FROM catalog.sku s JOIN inventory.stock_item st ON st.sku_id = s.id
                   WHERE s.colorway_id = c.id AND st.on_hand - st.reserved > 0) AS sold_out
FROM page JOIN catalog.colorway c ON c.id = page.id JOIN catalog.product p ON p.id = c.product_id
ORDER BY COALESCE(c.sale_price, c.list_price) ASC, c.id;

\echo '=== Q3 on sale, top_sellers (inner page query)'
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.code, p.slug, c.sold_count
FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED' AND c.sale_price IS NOT NULL
ORDER BY c.sold_count DESC, c.id LIMIT 48 OFFSET 0;

\echo '=== Q4 category + size in stock (CAT-06), price_asc (inner page query)'
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.code, p.slug, c.list_price
FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED'
  AND p.category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes-running'
                        WHERE d.path = r.path OR d.path LIKE r.path || '/%')
  AND EXISTS (SELECT 1 FROM catalog.sku s JOIN inventory.stock_item st ON st.sku_id = s.id
              WHERE s.colorway_id = c.id AND s.size_label IN ('42') AND st.on_hand - st.reserved > 0)
ORDER BY COALESCE(c.sale_price, c.list_price) ASC, c.id LIMIT 48 OFFSET 0;

\echo '=== Q5 sport + line, newest, page 10 (inner page query)'
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.code, p.slug
FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED' AND p.attributes ->> 'sport' IN ('running') AND p.line IN ('PERFORMANCE')
ORDER BY p.released_at DESC, c.id LIMIT 48 OFFSET 480;

\echo '=== Q6 no filter, price_asc, page 0'
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.id FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED' ORDER BY COALESCE(c.sale_price, c.list_price) ASC, c.id LIMIT 48;

\echo '=== Q7 no filter, top_sellers, page 50'
EXPLAIN (ANALYZE, BUFFERS)
SELECT c.id FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED' ORDER BY c.sold_count DESC, c.id LIMIT 48 OFFSET 2400;
