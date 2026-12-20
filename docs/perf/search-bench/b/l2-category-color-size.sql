WITH page AS (SELECT c.id FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id JOIN search_bench.document l ON l.colorway_id = c.id
WHERE p.status = 'PUBLISHED' AND NOT c.hidden AND p.category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes' WHERE d.path = r.path OR d.path LIKE r.path || '/%') AND c.color_families && '{black}' AND l.sizes && '{42}' ORDER BY p.released_at DESC, c.id LIMIT 48 OFFSET 0)
SELECT c.code, p.slug, p.name, p.line, p.gender, c.list_price, c.sale_price, c.currency,
 (SELECT i.url FROM catalog.colorway_image i WHERE i.colorway_id = c.id AND i.position = 0) AS image_url,
 (SELECT i.url FROM catalog.colorway_image i WHERE i.colorway_id = c.id AND i.position = 1) AS hover_image_url,
 (SELECT count(*) FROM catalog.colorway o WHERE o.product_id = p.id AND NOT o.hidden) AS color_count,
 ARRAY(SELECT b.badge FROM catalog.colorway_badge b WHERE b.colorway_id = c.id) AS badges,
 p.released_at > now() - interval '30 days' AS is_new, p.avg_rating, p.review_count,
 NOT EXISTS (SELECT 1 FROM catalog.sku s JOIN inventory.stock_item st ON st.sku_id = s.id
   WHERE s.colorway_id = c.id AND NOT s.hidden AND st.on_hand - st.reserved > 0) AS sold_out
FROM page JOIN catalog.colorway c ON c.id = page.id JOIN catalog.product p ON p.id = c.product_id ORDER BY p.released_at DESC, c.id;
SELECT count(*) FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id JOIN search_bench.document l ON l.colorway_id = c.id
WHERE p.status = 'PUBLISHED' AND NOT c.hidden AND p.category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes' WHERE d.path = r.path OR d.path LIKE r.path || '/%') AND c.color_families && '{black}' AND l.sizes && '{42}';
WITH base AS MATERIALIZED (SELECT p.gender, p.line, p.attributes ->> 'sport' AS sport, c.color_families, l.sizes FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id JOIN search_bench.document l ON l.colorway_id = c.id
WHERE p.status = 'PUBLISHED' AND NOT c.hidden AND p.category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes' WHERE d.path = r.path OR d.path LIKE r.path || '/%'))
SELECT 'gender', gender, count(*) FROM base WHERE color_families && '{black}' AND sizes && '{42}' GROUP BY gender
UNION ALL SELECT 'line', line, count(*) FROM base WHERE color_families && '{black}' AND sizes && '{42}' GROUP BY line
UNION ALL SELECT 'sport', sport, count(*) FROM base WHERE color_families && '{black}' AND sizes && '{42}' GROUP BY sport
UNION ALL SELECT 'color', v, count(*) FROM base, unnest(color_families) v WHERE sizes && '{42}' GROUP BY v
UNION ALL SELECT 'size', v, count(*) FROM base, unnest(sizes) v WHERE color_families && '{black}' GROUP BY v;
