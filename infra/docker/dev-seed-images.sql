-- WEB-08: point image URLs of a database seeded before v0.5.0 at the frontend SVG placeholders,
-- the same paths DevDataSeedService now writes: no host, so they load on whatever port the web runs. Dev data only; safe to run more than once.
--   docker exec -i strideshop-postgres-1 psql -U app -d strideshop < infra/docker/dev-seed-images.sql
-- Pass another base with: psql -v base=https://shop.example/seed-img ...
\if :{?base}
\else
  \set base '/seed-img'
\endif

UPDATE catalog.colorway_image i
   SET url = format('%s/%s/%s/%s/%s.svg',
                    :'base',
                    CASE WHEN cat.path LIKE '%/shoes/%' THEN 'shoe' ELSE 'apparel' END,
                    (SELECT string_agg(f, '-' ORDER BY f) FROM unnest(c.color_families) AS f),
                    c.code,
                    i.position + 1)
  FROM catalog.colorway c
  JOIN catalog.product p ON p.id = c.product_id
  JOIN catalog.category cat ON cat.id = p.category_id
 WHERE c.id = i.colorway_id;

-- Placed orders keep their own copy of the URL.
UPDATE ordering.order_line
   SET image_url = regexp_replace(image_url, '^https?://[^/]+/seed-img', :'base')
 WHERE image_url ~ '^https?://[^/]+/seed-img/';
