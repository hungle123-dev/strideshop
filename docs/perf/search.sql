-- SRCH-01: tìm kiếm + facet bằng PostgreSQL trên 15.000 sản phẩm (docs/perf/search.md).
-- Chạy trên DB đã seed 15.000 sản phẩm. Tạo mọi thứ trong schema tạm perf_search, xóa ở cuối.
\timing off
DROP SCHEMA IF EXISTS perf_search CASCADE;
CREATE SCHEMA perf_search;
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- unaccent() chỉ STABLE (phụ thuộc từ điển) nên không dùng trong index được; bọc lại, ghi rõ
-- từ điển, thành IMMUTABLE (cách làm chuẩn trong tài liệu PostgreSQL).
CREATE FUNCTION perf_search.fold(text) RETURNS text
  LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
  RETURN lower(public.unaccent('public.unaccent'::regdictionary, $1));

-- Nhãn tiếng Việt khách gõ mà catalog không lưu (web hiện nhãn này cho màu và môn).
CREATE TABLE perf_search.label (kind text, code text, label text, PRIMARY KEY (kind, code));
INSERT INTO perf_search.label VALUES
  ('color','black','Đen'),('color','white','Trắng'),('color','grey','Xám'),('color','blue','Xanh dương'),
  ('color','red','Đỏ'),('color','green','Xanh lá'),('color','yellow','Vàng'),('color','pink','Hồng'),
  ('color','beige','Be'),
  ('sport','running','Chạy bộ'),('sport','training','Tập luyện'),('sport','lifestyle','Hằng ngày'),
  ('sport','football','Bóng đá'),('sport','basketball','Bóng rổ');

-- Tài liệu tìm kiếm của một phối màu: tên, dòng, màu (tên + nhãn tiếng Việt), danh mục cả đường
-- đi (Nam Giày Giày chạy bộ), môn. Bỏ dấu, chữ thường.
CREATE VIEW perf_search.document_source AS
SELECT c.id AS colorway_id, c.product_id,
       perf_search.fold(concat_ws(' ',
         p.name, p.line, c.color_name,
         (SELECT string_agg(l.label, ' ') FROM perf_search.label l
           WHERE l.kind = 'color' AND l.code = ANY (c.color_families)),
         (SELECT string_agg(a.name, ' ' ORDER BY a.path) FROM catalog.category leaf
            JOIN catalog.category a ON leaf.path = a.path OR leaf.path LIKE a.path || '/%'
           WHERE leaf.id = p.category_id),
         (SELECT l.label FROM perf_search.label l
           WHERE l.kind = 'sport' AND l.code = p.attributes ->> 'sport'))) AS document
FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id;

\echo === A: tài liệu dựng lúc tìm (không lưu gì thêm), q = "aero runer"
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT d.colorway_id FROM perf_search.document_source d
JOIN catalog.colorway c ON c.id = d.colorway_id JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED' AND NOT c.hidden
  AND 'aero' <% d.document AND 'runer' <% d.document
ORDER BY word_similarity('aero', d.document) + word_similarity('runer', d.document) DESC, c.id
LIMIT 48;

-- B: lưu tài liệu trong materialized view của search, index trigram
\echo === B: dựng materialized view
\timing on
CREATE MATERIALIZED VIEW perf_search.colorway_document AS SELECT * FROM perf_search.document_source;
CREATE UNIQUE INDEX ON perf_search.colorway_document (colorway_id);
CREATE INDEX ix_document_trgm ON perf_search.colorway_document USING gin (document gin_trgm_ops);
\echo === B: làm mới (job mỗi phút)
REFRESH MATERIALIZED VIEW CONCURRENTLY perf_search.colorway_document;
\timing off
ANALYZE perf_search.colorway_document;
SELECT pg_size_pretty(pg_total_relation_size('perf_search.colorway_document')) AS view_total,
       pg_size_pretty(pg_relation_size('perf_search.ix_document_trgm')) AS trgm_index;

\echo === B: q = "aero runer"
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT d.colorway_id FROM perf_search.colorway_document d
JOIN catalog.colorway c ON c.id = d.colorway_id JOIN catalog.product p ON p.id = c.product_id
WHERE p.status = 'PUBLISHED' AND NOT c.hidden
  AND 'aero' <% d.document AND 'runer' <% d.document
ORDER BY word_similarity('aero', d.document) + word_similarity('runer', d.document) DESC, c.id
LIMIT 48;

\echo === B: q = "giay chay bo" (không dấu) cho ra gì
SELECT p.name, c.color_name, d.document FROM perf_search.colorway_document d
JOIN catalog.colorway c ON c.id = d.colorway_id JOIN catalog.product p ON p.id = c.product_id
WHERE 'giay' <% d.document AND 'chay' <% d.document AND 'bo' <% d.document
LIMIT 3;

\echo === facet: không lọc gì (cả cửa hàng, trường hợp nặng nhất)
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
WITH base AS (
  SELECT p.gender, p.line, p.attributes ->> 'sport' AS sport, c.color_families,
         ARRAY(SELECT s.size_label FROM catalog.sku s JOIN inventory.stock_item st ON st.sku_id = s.id
                WHERE s.colorway_id = c.id AND NOT s.hidden AND st.on_hand - st.reserved > 0) AS sizes
  FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
  WHERE p.status = 'PUBLISHED' AND NOT c.hidden)
SELECT 'gender' AS facet, gender AS value, count(*) FROM base GROUP BY gender
UNION ALL SELECT 'line', line, count(*) FROM base GROUP BY line
UNION ALL SELECT 'sport', sport, count(*) FROM base GROUP BY sport
UNION ALL SELECT 'color', v, count(*) FROM base, unnest(color_families) v GROUP BY v
UNION ALL SELECT 'size', v, count(*) FROM base, unnest(sizes) v GROUP BY v;

\echo === facet: danh mục men-shoes, đã chọn màu đen + size 42 (mỗi facet bỏ qua chính nó, D-9)
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
WITH base AS (
  SELECT p.gender, p.line, p.attributes ->> 'sport' AS sport, c.color_families,
         ARRAY(SELECT s.size_label FROM catalog.sku s JOIN inventory.stock_item st ON st.sku_id = s.id
                WHERE s.colorway_id = c.id AND NOT s.hidden AND st.on_hand - st.reserved > 0) AS sizes
  FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
  WHERE p.status = 'PUBLISHED' AND NOT c.hidden
    AND p.category_id IN (SELECT d.id FROM catalog.category d JOIN catalog.category r ON r.slug = 'men-shoes'
                           WHERE d.path = r.path OR d.path LIKE r.path || '/%'))
SELECT 'gender' AS facet, gender AS value, count(*) FROM base
 WHERE color_families && '{black}' AND sizes && '{42}' GROUP BY gender
UNION ALL SELECT 'line', line, count(*) FROM base
 WHERE color_families && '{black}' AND sizes && '{42}' GROUP BY line
UNION ALL SELECT 'sport', sport, count(*) FROM base
 WHERE color_families && '{black}' AND sizes && '{42}' GROUP BY sport
UNION ALL SELECT 'color', v, count(*) FROM base, unnest(color_families) v
 WHERE sizes && '{42}' GROUP BY v
UNION ALL SELECT 'size', v, count(*) FROM base, unnest(sizes) v
 WHERE color_families && '{black}' GROUP BY v;

\echo === gợi ý: "aer" (đang gõ dở), 8 sản phẩm
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT * FROM (
  SELECT DISTINCT ON (d.product_id) d.product_id, c.code, p.name, word_similarity('aer', d.document) AS score
  FROM perf_search.colorway_document d
  JOIN catalog.colorway c ON c.id = d.colorway_id JOIN catalog.product p ON p.id = c.product_id
  WHERE p.status = 'PUBLISHED' AND NOT c.hidden AND 'aer' <% d.document
  ORDER BY d.product_id, score DESC, c.sort_order) best
ORDER BY score DESC, name LIMIT 8;

DROP SCHEMA perf_search CASCADE;
