SELECT DISTINCT ON (c.product_id) c.product_id, c.code, p.name FROM search_bench.listing l
JOIN catalog.colorway c ON c.id = l.colorway_id JOIN catalog.product p ON p.id = c.product_id
WHERE l.listed AND l.tsv @@ to_tsquery('simple', 'aer:*') ORDER BY c.product_id LIMIT 8;
