-- V34: search index of the search module (SRCH-02; ADR-0017, M6 plan D-9, D-10, docs/perf/search.md).
--
-- A narrow copy of what the shop lists, one row per colorway, rebuilt every minute by the search job
-- (SearchIndexJdbcAdapter). Listing results still come from catalog + inventory as before; this copy
-- answers "which colorways match the words" and the facet counts, which are too slow to compute
-- from the live tables on large lists (counting sizes in stock joins every SKU with its stock).

CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA public;
CREATE EXTENSION IF NOT EXISTS pg_trgm WITH SCHEMA public;

CREATE SCHEMA search;

-- Lowercase without accents: "Giày chạy bộ" -> "giay chay bo", "Đỏ" -> "do" (D-10). unaccent() is only
-- STABLE (it reads a dictionary); naming the dictionary makes the result fixed, so it may be IMMUTABLE
-- and used the same way when indexing and when searching.
CREATE FUNCTION search.fold(text) RETURNS text
  LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
  RETURN lower(public.unaccent('public.unaccent'::regdictionary, $1));

-- Vietnamese words customers type that the catalog does not store: the web shows these labels for
-- colour families and sports (frontend shared/i18n/vi.ts, facetValues). Category names are already
-- Vietnamese in the catalog.
CREATE TABLE search.label (
  kind  text NOT NULL,                 -- 'color' | 'sport'
  code  text NOT NULL,                 -- colorway.color_families / product.attributes.sport
  label text NOT NULL,
  CONSTRAINT pk_label PRIMARY KEY (kind, code),
  CONSTRAINT ck_label_kind CHECK (kind IN ('color', 'sport'))
);
INSERT INTO search.label (kind, code, label) VALUES
  ('color', 'black', 'Đen'), ('color', 'white', 'Trắng'), ('color', 'grey', 'Xám'),
  ('color', 'blue', 'Xanh dương'), ('color', 'red', 'Đỏ'), ('color', 'green', 'Xanh lá'),
  ('color', 'yellow', 'Vàng'), ('color', 'pink', 'Hồng'), ('color', 'beige', 'Be'),
  ('sport', 'running', 'Chạy bộ'), ('sport', 'training', 'Tập luyện'),
  ('sport', 'lifestyle', 'Hằng ngày'), ('sport', 'football', 'Bóng đá'),
  ('sport', 'basketball', 'Bóng rổ');

CREATE TABLE search.listing (
  colorway_id uuid        NOT NULL,
  product_id  uuid        NOT NULL,
  category_id uuid        NOT NULL,
  listed      boolean     NOT NULL,     -- product PUBLISHED and colorway not hidden
  gender      text        NOT NULL,
  line        text        NOT NULL,
  sport       text,
  colors      text[]      NOT NULL,
  sizes       text[]      NOT NULL,     -- sizes in stock, as of the last rebuild
  price       bigint      NOT NULL,     -- effective price: sale price if any
  on_sale     boolean     NOT NULL,
  sort_order  int         NOT NULL,     -- colorway order within the product (suggestions, SRCH-03)
  sold_count  int         NOT NULL,     -- best sellers first in suggestions, as of the last rebuild
  -- name, line, colour name and labels, every category on the path, sport; folded
  terms       tsvector    NOT NULL,
  -- one entry per facet value of this colorway: 'gender:MEN', 'color:black', 'size:42'
  facet_keys  text[]      NOT NULL,
  CONSTRAINT pk_listing PRIMARY KEY (colorway_id)
);
CREATE INDEX ix_listing_terms ON search.listing USING gin (terms);
CREATE INDEX ix_listing_category_id ON search.listing (category_id);

-- Every word of a listed colorway, to turn a mistyped word into the nearest real one ("runer" ->
-- "runner") before the full-text match: the pg_trgm documentation's "table of unique words".
CREATE TABLE search.word (
  word text NOT NULL,
  CONSTRAINT pk_word PRIMARY KEY (word)
);
CREATE INDEX ix_word_trgm ON search.word USING gin (word gin_trgm_ops);
