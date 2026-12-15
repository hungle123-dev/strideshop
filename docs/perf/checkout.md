# Đặt đơn: đo sơ bộ ở 20 đơn/giây (REL-04)

| | |
|---|---|
| **Câu hỏi** | `POST /api/v1/checkout/orders` có đạt p95 < 800 ms ở 20 RPS (NFR-PERF-02) không? |
| **Kết luận** | Đạt ở máy dev: p95 59 ms, 0 lỗi, kể cả khi vừa khởi động. Lần đo đầu tiên thì **không**: backend treo, sửa ở REV-03 ([review](../reviews/2026-12-13-checkout-load.md)) |
| **Đo lại (REL-05)** | Sau M4 (đăng nhập, phân quyền, `expectedTotal`): p95 54,5 ms, 0 lỗi, không tệ hơn mốc. Xem [§4](#4-đo-lại-sau-m4-rel-05) |
| **Dữ liệu** | `DevDataSeedService` (seed 42): 35.632 SKU; 2.000 SKU được nạp tồn kho 100.000 |
| **Script** | [checkout.mjs](checkout.mjs): nhịp gửi cố định, không chờ request trước xong; nửa COD, nửa thẻ; bỏ 10 giây đầu |
| **Môi trường** | Windows 11, 20 luồng CPU, JDK 26, PostgreSQL 16 (Docker), cổng thanh toán giả, pool 10 kết nối, script và server cùng máy. 2026-12-13 |

Đây là mốc để so sánh, **không phải** số của production: mạng gần như bằng 0 và chỉ chạy một lần. Đo bằng k6 trên môi trường giống thật ở M5.

## 1. Kết quả

Thời gian của riêng request đặt đơn, không tính bước thêm vào giỏ:

| Phép đo | n | Lỗi | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| 20 đơn/giây, server vừa khởi động | 1.200 | 0 | 37,3 ms | **59,1 ms** | 73,0 ms | 113,4 ms |
| – COD | 600 | 0 | 39,6 ms | 62,4 ms | 74,1 ms | 113,4 ms |
| – Thẻ | 600 | 0 | 35,4 ms | 54,3 ms | 67,2 ms | 101,6 ms |
| 20 đơn/giây, tất cả mua cùng một SKU | 1.200 | 0 | 31,6 ms | 51,3 ms | 68,9 ms | 139,6 ms |

- COD chậm hơn thẻ một chút vì có thêm bước trừ kho.
- Cùng một SKU không chậm hơn rõ: transaction ngắn nên khóa dòng tồn kho được nhả nhanh. Lượt này chạy sau, khi JVM đã nóng, nên đừng so trực tiếp với dòng đầu.

Dồn cùng một lúc:

| Phép đo | Lỗi | p50 | max |
|---|---|---|---|
| 50 đơn thẻ | 0 | 224 ms | 270 ms |
| 50 đơn COD | 0 | 294 ms | 358 ms |
| 200 đơn thẻ | 0 | 952 ms | 1.197 ms |
| 200 đơn COD | 0 | 1.220 ms | 1.536 ms |

Đơn phải xếp hàng chờ 10 kết nối DB nên thời gian tăng gần đều theo số đơn. Sau mọi lượt đo, số hàng đã bán và đang giữ khớp với đơn, giỏ COD được xóa hết.

## 2. Thời gian gọi Stripe (báo riêng)

Đặt đơn không gọi Stripe. Bước mở ô nhập thẻ (`POST …/{orderNumber}/payment`) thì có. Gọi tuần tự 10 đơn, Stripe test mode, từ Việt Nam, 2026-12-14:

| Lời gọi | Trung vị | Nhỏ nhất | Lớn nhất |
|---|---|---|---|
| Tạo lần thử mới | 398 ms | 351 ms | 561 ms |
| Đọc lại lần thử đang mở | 333 ms | 318 ms | 499 ms |

Gần như toàn bộ là thời gian mạng và Stripe. Nếu còn gọi trong transaction đặt đơn như bản ORD-05 đầu tiên, mỗi đơn sẽ giữ khóa tồn kho thêm chừng đó.

## 3. Cách đo lại

Dùng DB riêng, vì mỗi lượt tạo hàng nghìn đơn:

```bash
docker run -d --rm --name strideshop-perf -e POSTGRES_USER=app -e POSTGRES_PASSWORD=app \
  -e POSTGRES_DB=strideshop -p 127.0.0.1:55499:5432 postgres:16-alpine

# Seed một lần, rồi tắt và chạy lại không có profile seed. STRIPE_SECRET_KEY rỗng → cổng giả.
cd backend
POSTGRES_PORT=55499 STRIPE_SECRET_KEY= ./mvnw spring-boot:run \
  -Dspring-boot.run.profiles=local,seed -Dspring-boot.run.arguments=--server.port=8091

# Nạp tồn kho cho 2.000 SKU đang bán và lấy danh sách
docker exec -i strideshop-perf psql -U app -d strideshop -qAt <<'SQL' > skus.txt
UPDATE inventory.stock_item SET on_hand = 100000 WHERE sku_id IN (
  SELECT s.id FROM catalog.sku s
  JOIN catalog.colorway c ON c.id = s.colorway_id
  JOIN catalog.product p ON p.id = c.product_id
  WHERE p.status = 'PUBLISHED' ORDER BY s.id LIMIT 2000);
SELECT sku_id FROM inventory.stock_item WHERE on_hand = 100000;
SQL

node docs/perf/checkout.mjs http://localhost:8091 20 60 < skus.txt              # rải 2.000 SKU
head -1 skus.txt | node docs/perf/checkout.mjs http://localhost:8091 20 60      # cùng một SKU
```

Các dòng "dồn cùng một lúc" đo bằng script tạm. Trường hợp đó có test giữ: `CheckoutConcurrencyIT.moreBuyersThanPooledConnections_everyOrderIsPlaced_andEveryCartEmptied`.

## 4. Đo lại sau M4 (REL-05)

Tiêu chí M4: p95 đặt đơn không tệ hơn mốc ở §1 quá 20% (tức ≤ 71 ms). Giữa hai lần đo, mọi request đi qua thêm Spring Security (kiểm token nếu có, bảng quyền), và đặt đơn phải gửi `expectedTotal` (ORD-11), so với tổng tính lại trong cùng transaction. Script có thêm bước `/checkout/quote` trước khi đặt, không tính giờ. Vẫn là khách vãng lai, để so được với mốc.

Cùng dữ liệu (seed 42, 35.632 SKU, 2.000 SKU nạp 100.000), cùng máy, cùng cách chạy ở §3, server vừa khởi động. 2026-12-15:

| Phép đo | n | Lỗi | p50 | p95 | p99 | max | p95 ở mốc |
|---|---|---|---|---|---|---|---|
| 20 đơn/giây, rải 2.000 SKU | 1.200 | 0 | 33,0 ms | **54,5 ms** | 84,1 ms | 174,3 ms | 59,1 ms |
| – COD | 600 | 0 | 33,9 ms | 57,9 ms | 88,0 ms | 108,5 ms | 62,4 ms |
| – Thẻ | 600 | 0 | 32,0 ms | 51,4 ms | 67,9 ms | 174,3 ms | 54,3 ms |
| 20 đơn/giây, tất cả mua cùng một SKU | 1.200 | 0 | 33,8 ms | 48,8 ms | 64,8 ms | 113,6 ms | 51,3 ms |

- **Đạt**: p95 không tăng, nằm trong độ dao động của một lần đo. Phần thêm vào (kiểm token, so tổng tiền) không đáng kể so với các câu SQL của đặt đơn.
- Sau hai lượt: 1.400 đơn COD, 1.400 đơn thẻ đang chờ; tổng `reserved` = 1.400 đúng bằng số đơn thẻ đang chờ, không SKU nào `on_hand − reserved < 0`.
- Chưa đo đơn của thành viên: mỗi tài khoản phải đăng ký trước (BCrypt cost 12), đăng ký hàng nghìn tài khoản trong lúc đo sẽ làm sai số. Đo cùng k6 ở M5.

