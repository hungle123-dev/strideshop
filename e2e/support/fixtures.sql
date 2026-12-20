-- Dữ liệu cố định của E2E, nạp lại trước mỗi lần chạy. Viết tay và ít, để đọc test là biết vì sao
-- kết quả đúng; không dùng DevDataSeedService vì nó sinh ngẫu nhiên.
--
-- Danh mục Men > Shoes > Running:
--   Aero Runner  đen    size 42 còn hàng           ← sản phẩm được mua
--   Aero Runner  trắng  size 42 còn hàng           lọc màu đen phải loại
--   Swift Glide  đen    size 42 HẾT, 43 1/3 còn    lọc size 42 phải loại (02 §5.2)
--   Drift Trail  đen    hết mọi size               trang chi tiết phải khóa nút mua

TRUNCATE common.idempotency_key, payment.payment, payment.processed_provider_event,
  ordering.orders, inventory.reservation, inventory.inventory_movement, inventory.stock_item,
  cart.cart, cart.wishlist_item, customer.address_book, identity.account, catalog.product, catalog.category CASCADE;

INSERT INTO catalog.category (id, parent_id, slug, name, path, sort_order) VALUES
  ('c0000000-0000-4000-8000-000000000001', NULL, 'men', 'Nam', 'men', 0),
  ('c0000000-0000-4000-8000-000000000002', 'c0000000-0000-4000-8000-000000000001',
   'men-shoes', 'Giày', 'men/shoes', 1),
  ('c0000000-0000-4000-8000-000000000003', 'c0000000-0000-4000-8000-000000000002',
   'men-shoes-running', 'Giày chạy bộ', 'men/shoes/running', 0);

INSERT INTO catalog.product (id, slug, name, description, line, gender, category_id, attributes,
                             status, released_at)
SELECT p.id::uuid, p.slug, p.name, 'E2E product', CASE WHEN p.slug = 'drift-trail' THEN 'SPORTSWEAR' ELSE 'PERFORMANCE' END, 'MEN',
       'c0000000-0000-4000-8000-000000000003', '{"sport": "running"}', 'PUBLISHED',
       TIMESTAMPTZ '2026-01-01 00:00:00Z'
FROM (VALUES
  ('a0000000-0000-4000-8000-000000000001', 'aero-runner', 'Aero Runner'),
  ('a0000000-0000-4000-8000-000000000002', 'swift-glide', 'Swift Glide'),
  ('a0000000-0000-4000-8000-000000000003', 'drift-trail', 'Drift Trail')
) AS p (id, slug, name);

INSERT INTO catalog.colorway (id, product_id, code, color_name, color_families, list_price,
                              sort_order)
VALUES
  ('b0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000001',
   'AERO1', 'Midnight Black', '{black}', 900000, 0),
  ('b0000000-0000-4000-8000-000000000002', 'a0000000-0000-4000-8000-000000000001',
   'AERO2', 'Arctic White', '{white}', 900000, 1),
  ('b0000000-0000-4000-8000-000000000003', 'a0000000-0000-4000-8000-000000000002',
   'SWIFT1', 'Midnight Black', '{black}', 1200000, 0),
  ('b0000000-0000-4000-8000-000000000004', 'a0000000-0000-4000-8000-000000000003',
   'DRIFT1', 'Midnight Black', '{black}', 1500000, 0);

INSERT INTO catalog.colorway_image (colorway_id, position, url)
SELECT id, 0, '/seed-img/shoe/' || color_families[1] || '/' || code || '/1.svg'
FROM catalog.colorway;

INSERT INTO catalog.sku (id, colorway_id, code, size_label, size_order)
SELECT gen_random_uuid(), c.id, c.code || '-' || s.size_order, s.size_label, s.size_order
FROM catalog.colorway c
CROSS JOIN (VALUES ('41 1/3', 413), ('42', 420), ('43 1/3', 433)) AS s (size_label, size_order);

INSERT INTO inventory.stock_item (sku_id, on_hand)
-- nhiều để chạy lặp (--repeat-each) không hết hàng giữa chừng
SELECT id, CASE WHEN code LIKE 'DRIFT1-%' OR code = 'SWIFT1-420' THEN 0 ELSE 1000 END
FROM catalog.sku;
