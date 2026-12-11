# Truy vấn PLP: đo trước/sau index (CAT-07)

| | |
|---|---|
| **Câu hỏi** | `GET /api/v1/products` trên ~36.000 SKU có đạt p95 < 100 ms ở DB (nền NFR-PERF-01) không? Cần index nào? |
| **Kết luận** | Đạt rất xa: p95 2,4–7,6 ms. Chỉ thêm **một** index (giá hiệu lực) và **viết lại một chỗ** của câu truy vấn; các index "dự kiến" ở [05 §4](../05-database-design.md#4-index-cho-truy-vấn-plp) đều được đo và bỏ vì planner không dùng. |
| **Dữ liệu** | `DevDataSeedService` (seed 42): 1.500 sản phẩm (~3% DRAFT), 4.454 colorway, 35.632 SKU, 35.632 dòng tồn kho (~15% hết hàng), 33 danh mục |
| **SQL đo** | [plp-query.sql](plp-query.sql) — đúng câu SQL `ProductListingJdbcAdapter` sinh ra, thay tham số bằng giá trị |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, 20 luồng CPU, cấu hình mặc định. 2026-12-11 |

Tái hiện:

```bash
docker compose -f infra/docker/docker-compose.yml up -d
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local,seed   # seed ~18 s rồi chạy API
docker exec -i strideshop-postgres-1 psql -U app -d strideshop < docs/perf/plp-query.sql
```

## 1. Các truy vấn

| # | Kịch bản | URL tương ứng |
|---|---|---|
| Q1 | Danh mục + cây con, mới nhất | `?category=men-shoes` |
| Q1-count | Đếm tổng cho Q1 | (cùng request) |
| Q2 | Giới tính + màu (OR) + khoảng giá, giá tăng | `?gender=MEN&color=black,white&priceMin=1000000&priceMax=3000000&sort=price_asc` |
| Q3 | Đang sale, bán chạy | `?onSale=true&sort=top_sellers` |
| Q4 | Danh mục + size còn hàng (CAT-06), giá tăng | `?category=men-shoes-running&size=42&sort=price_asc` |
| Q5 | Sport + line, mới nhất, trang 11 | `?sport=running&line=PERFORMANCE&page=10` |
| Q6 | Không lọc, giá tăng | `?sort=price_asc` |
| Q7 | Không lọc, bán chạy, trang 51 | `?sort=top_sellers&page=50` |

## 2. Trước: chỉ có index của V1/V2 (khoá chính, khoá ngoại, unique)

`Execution Time` của `EXPLAIN (ANALYZE, BUFFERS)`, cùng một lần chạy:

| Q1 | Q1-count | Q2 | Q3 | Q4 | Q5 | Q6 | Q7 |
|---|---|---|---|---|---|---|---|
| **16,95 ms** | 0,66 | 2,21 | 0,99 | 1,54 | 0,49 | 1,33 | 2,13 |

Q1 chậm nhất, nhưng **không vì thiếu index**. Plan cho thấy cột `sold_out` (`NOT EXISTS` trên `sku` + `stock_item`) được tính bằng *hashed SubPlan*: PostgreSQL quét **toàn bộ** 35.632 SKU và 30.210 dòng tồn kho để dựng bảng băm, trong khi trang chỉ cần 48 dòng:

```
->  Seq Scan on sku s  (actual rows=35632 loops=1)
->  Seq Scan on stock_item st  (actual rows=30210 loops=1)
Execution Time: 16.954 ms
```

## 3. Thử nghiệm

Index thử trong `BEGIN … ROLLBACK`, cùng dữ liệu:

| Thay đổi | Truy vấn | Trước | Sau | Planner dùng? | Giữ? |
|---|---|---|---|---|---|
| Chọn 48 id của trang trong CTE `page` rồi mới tính ảnh/badge/`sold_out` | Q1 | 16,95 ms | 2,57 ms | — | ✅ viết lại adapter |
| `colorway ((COALESCE(sale_price, list_price)), id)` | Q6 | 1,33 ms | 0,21 ms | Có (Index Scan, dừng sau 50 dòng) | ✅ V3 |
| cùng index | Q2 | 2,21 ms | 0,34 ms | Có | (như trên) |
| `colorway (sold_count DESC, id)` | Q7 | 2,13 ms | 2,20 ms | **Không** (OFFSET 2.400 → seq scan + sort rẻ hơn) | ❌ |
| `colorway USING gin (color_families)` | Q2 | — | — | **Không** (đi theo index giá) | ❌ |
| `product (status, gender, category_id)`, `category (path text_pattern_ops)`, GIN `attributes` | Q1, Q5 | — | — | Không cần: `ix_product_category_id` + 33 danh mục, 1.500 sản phẩm | ❌ chưa tạo |

## 4. Sau: V3 + truy vấn viết lại

`EXPLAIN (ANALYZE)`, 3 lần chạy (ms):

| Lần | Q1 | Q1-count | Q2 | Q3 | Q4 | Q5 | Q6 | Q7 |
|---|---|---|---|---|---|---|---|---|
| 1 | 2,54 | 0,61 | 1,65 | 0,92 | 1,08 | 0,48 | 0,22 | 2,32 |
| 2 | 1,97 | 0,47 | 1,15 | 0,91 | 1,33 | 0,40 | 0,14 | 3,47 |
| 3 | 2,17 | 0,46 | 1,25 | 0,91 | 0,77 | 0,42 | 0,20 | 2,24 |

Không còn `Seq Scan on sku` trong bất kỳ plan nào.

**Độ trễ dưới tải** (`pgbench -c 4 -j 4 -T 15`, câu đầy đủ gồm CTE + chi tiết, trong container DB):

| Truy vấn | Số lần | p50 | **p95** | p99 | max | tps |
|---|---|---|---|---|---|---|
| Q1 danh mục, mới nhất | 20.814 | 2,82 ms | **3,32 ms** | 4,06 ms | 25,5 ms | 1.388 |
| Q2 màu + giá | 29.043 | 2,02 ms | **2,38 ms** | 2,89 ms | 11,8 ms | 1.936 |
| Q4 danh mục + size còn hàng (category `men-shoes`) | 10.033 | 5,72 ms | **7,58 ms** | 9,78 ms | 21,6 ms | 669 |

Mục tiêu p95 < 100 ms ở DB: **đạt**, dư hơn 10 lần. Đo cả request HTTP (không cache, máy dev): `?category=men-shoes&size=42&color=black,white&sort=price_asc` ≈ 20 ms kể cả JSON.

## 5. Bài học

- Đo trước khi thêm index: 5/6 index "dự kiến" ở 05 §4 không được planner dùng ở quy mô này; thêm vào chỉ làm chậm ghi.
- Chỗ chậm nhất là **hình dạng câu truy vấn** (cột tính bằng subquery bị tính cho cả bảng), không phải thiếu index. "Lấy id của trang trước, tính chi tiết sau" là cách sửa chung cho mọi trang danh sách.
- Đo lại khi: dữ liệu ×10 (M6, `strideshop.seed.products=15000`), thêm facet, hoặc p95 thật từ Prometheus (M4) vượt 100 ms.
