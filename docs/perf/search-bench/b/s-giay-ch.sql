SELECT * FROM (SELECT DISTINCT ON (product_id) product_id, colorway_id, dist FROM (
  SELECT l.colorway_id, c.product_id, 'giay ch' <<-> l.document AS dist
  FROM search_bench.document l JOIN catalog.colorway c ON c.id = l.colorway_id JOIN catalog.product p ON p.id = c.product_id
  WHERE p.status = 'PUBLISHED' AND NOT c.hidden
  ORDER BY 'giay ch' <<-> l.document LIMIT 64) near ORDER BY product_id, dist) best
ORDER BY dist LIMIT 8;
