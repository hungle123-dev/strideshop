WITH page AS (SELECT colorway_id AS id FROM search_bench.listing WHERE listed AND category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes' WHERE d.path = r.path OR d.path LIKE r.path || '/%') AND colors && '{black}' AND sizes && '{42}' ORDER BY released_at DESC, colorway_id LIMIT 48)
SELECT c.code, p.slug, p.name, p.line, p.gender, c.list_price, c.sale_price, c.currency,
 (SELECT i.url FROM catalog.colorway_image i WHERE i.colorway_id = c.id AND i.position = 0) AS image_url,
 (SELECT i.url FROM catalog.colorway_image i WHERE i.colorway_id = c.id AND i.position = 1) AS hover_image_url,
 (SELECT count(*) FROM catalog.colorway o WHERE o.product_id = p.id AND NOT o.hidden) AS color_count,
 ARRAY(SELECT b.badge FROM catalog.colorway_badge b WHERE b.colorway_id = c.id) AS badges,
 p.released_at > now() - interval '30 days' AS is_new, p.avg_rating, p.review_count,
 NOT EXISTS (SELECT 1 FROM catalog.sku s JOIN inventory.stock_item st ON st.sku_id = s.id
   WHERE s.colorway_id = c.id AND NOT s.hidden AND st.on_hand - st.reserved > 0) AS sold_out
FROM page JOIN catalog.colorway c ON c.id = page.id JOIN catalog.product p ON p.id = c.product_id ORDER BY p.released_at DESC, c.id;
WITH m AS MATERIALIZED (SELECT keys, colors && '{black}' AS p_color, sizes && '{42}' AS p_size FROM search_bench.listing WHERE listed AND category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes' WHERE d.path = r.path OR d.path LIKE r.path || '/%'))
SELECT 'total', count(*) FROM m WHERE p_color AND p_size
UNION ALL
SELECT k, count(*) FROM m, unnest(keys) k
WHERE CASE split_part(k, ':', 1) WHEN 'color' THEN p_size WHEN 'size' THEN p_color ELSE p_color AND p_size END
GROUP BY k;
