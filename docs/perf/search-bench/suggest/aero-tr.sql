-- SRCH-03: câu gợi ý thật (ProductSuggestionJdbcAdapter), q = 'aero tr'
WITH prefix AS (
  SELECT to_tsquery('simple', string_agg(quote_literal(t) || ':*', ' & ')) AS query
  FROM unnest(tsvector_to_array(to_tsvector('simple', search.fold('aero tr')))) AS t),
hit AS (
  SELECT DISTINCT ON (l.product_id) l.colorway_id, l.sold_count
  FROM search.listing l, prefix
  WHERE l.listed AND l.terms @@ prefix.query
  ORDER BY l.product_id, l.sort_order, l.colorway_id),
top AS (
  SELECT colorway_id, sold_count FROM hit
  ORDER BY sold_count DESC, colorway_id
  LIMIT 16)
SELECT c.code, p.slug, p.name, c.color_name, c.list_price, c.sale_price, c.currency,
       (SELECT i.url FROM catalog.colorway_image i
         WHERE i.colorway_id = c.id AND i.position = 0) AS image_url
FROM top
JOIN catalog.colorway c ON c.id = top.colorway_id
JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED' AND NOT c.hidden
ORDER BY top.sold_count DESC, p.name, c.id
LIMIT 8
;
