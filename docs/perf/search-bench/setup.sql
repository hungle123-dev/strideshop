-- SRCH-01 (../search.md): dựng cách B và C trong schema tạm search_bench, trên DB đã seed 15.000 sản phẩm.
-- B: search_bench.document (tài liệu bỏ dấu + size còn hàng), index trigram, đọc kèm bảng catalog.
-- C: search_bench.listing hẹp, đủ cột để lọc, tsvector, mảng khóa facet; search_bench.word để sửa lỗi gõ.
DROP SCHEMA IF EXISTS search_bench CASCADE;
CREATE SCHEMA search_bench;
CREATE EXTENSION IF NOT EXISTS unaccent;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE FUNCTION search_bench.fold(text) RETURNS text
  LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
  RETURN lower(public.unaccent('public.unaccent'::regdictionary, $1));
CREATE TABLE search_bench.label (kind text, code text, label text, PRIMARY KEY (kind, code));
INSERT INTO search_bench.label VALUES
  ('color','black','Đen'),('color','white','Trắng'),('color','grey','Xám'),('color','blue','Xanh dương'),
  ('color','red','Đỏ'),('color','green','Xanh lá'),('color','yellow','Vàng'),('color','pink','Hồng'),
  ('color','beige','Be'),
  ('sport','running','Chạy bộ'),('sport','training','Tập luyện'),('sport','lifestyle','Hằng ngày'),
  ('sport','football','Bóng đá'),('sport','basketball','Bóng rổ');
\timing on
CREATE MATERIALIZED VIEW search_bench.document AS
SELECT c.id AS colorway_id,
       search_bench.fold(concat_ws(' ',
         p.name, p.line, c.color_name,
         (SELECT string_agg(l.label, ' ') FROM search_bench.label l
           WHERE l.kind = 'color' AND l.code = ANY (c.color_families)),
         (SELECT string_agg(a.name, ' ' ORDER BY a.path) FROM catalog.category leaf
            JOIN catalog.category a ON leaf.path = a.path OR leaf.path LIKE a.path || '/%'
           WHERE leaf.id = p.category_id),
         (SELECT l.label FROM search_bench.label l
           WHERE l.kind = 'sport' AND l.code = p.attributes ->> 'sport'))) AS document,
       COALESCE(sz.sizes, '{}') AS sizes
FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
LEFT JOIN (SELECT s.colorway_id, array_agg(s.size_label ORDER BY s.size_order) AS sizes
           FROM catalog.sku s JOIN inventory.stock_item st ON st.sku_id = s.id
           WHERE NOT s.hidden AND st.on_hand - st.reserved > 0 GROUP BY s.colorway_id) sz
  ON sz.colorway_id = c.id;
CREATE UNIQUE INDEX ON search_bench.document (colorway_id);
CREATE INDEX ON search_bench.document USING gin (document gin_trgm_ops);
CREATE INDEX ON search_bench.document USING gist (document gist_trgm_ops);
\echo === B: làm mới
REFRESH MATERIALIZED VIEW CONCURRENTLY search_bench.document;
\echo === C: dựng bảng hẹp (job sẽ làm lại mỗi phút)
CREATE TABLE search_bench.listing AS
SELECT c.id AS colorway_id, c.product_id, p.category_id, p.gender, p.line, p.attributes ->> 'sport' AS sport,
       c.color_families AS colors, d.sizes, COALESCE(c.sale_price, c.list_price) AS price,
       c.sale_price IS NOT NULL AS on_sale, p.released_at, c.sold_count,
       (p.status = 'PUBLISHED' AND NOT c.hidden) AS listed,
       to_tsvector('simple', d.document) AS tsv,
       ARRAY['gender:' || p.gender, 'line:' || p.line, 'sport:' || (p.attributes ->> 'sport')]
         || ARRAY(SELECT 'color:' || x FROM unnest(c.color_families) x)
         || ARRAY(SELECT 'size:' || x FROM unnest(d.sizes) x) AS keys
FROM catalog.colorway c JOIN catalog.product p ON p.id = c.product_id
JOIN search_bench.document d ON d.colorway_id = c.id;
ALTER TABLE search_bench.listing ADD PRIMARY KEY (colorway_id);
CREATE INDEX ON search_bench.listing USING gin (tsv);
CREATE INDEX ON search_bench.listing (category_id);
CREATE TABLE search_bench.word AS SELECT word FROM ts_stat('SELECT tsv FROM search_bench.listing');
CREATE INDEX ON search_bench.word USING gin (word gin_trgm_ops);
\timing off
VACUUM ANALYZE search_bench.document; VACUUM ANALYZE search_bench.listing; VACUUM ANALYZE search_bench.word;
SELECT pg_size_pretty(pg_total_relation_size('search_bench.document')) AS b_document,
       pg_size_pretty(pg_total_relation_size('search_bench.listing')) AS c_listing,
       (SELECT count(*) FROM search_bench.word) AS c_words;
