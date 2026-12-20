# Tìm kiếm và facet bằng PostgreSQL: đo trước khi chốt (SRCH-01)

| | |
|---|---|
| **Câu hỏi** | PostgreSQL có đủ cho tìm kiếm (gõ sai nhẹ, không dấu), facet đếm (D-9) và gợi ý khi gõ ở quy mô 15.000 sản phẩm không? Ngưỡng chốt trước khi đo ([m6-plan](../sprints/m6-plan.md#srch-01--đo-và-chốt-công-cụ-tìm-kiếm-3-sp)): p95 ở mức DB **dưới 100 ms** cho một danh sách có đủ facet, **dưới 50 ms** cho gợi ý |
| **Kết luận** | Tìm kiếm và gợi ý **đạt**, dư nhiều (cách C: 10–45 ms, gợi ý 2 ms). Danh sách có facet **đạt với danh mục con và từ khóa hẹp** (75 ms), **chưa đạt khi tập kết quả lớn**: danh mục gốc (~14.000 phối màu) 140 ms, từ khóa một chữ rất rộng ("giay", ~27.000) 224 ms. Ở quy mô hiện tại (1.500 sản phẩm) mọi trường hợp dưới 35 ms. Chỗ tốn là **đếm**, không phải tìm: đếm facet phải đi qua mọi dòng khớp |
| **Dữ liệu** | `DevDataSeedService` seed 42, `strideshop.seed.products=15000`: 15.000 sản phẩm, 44.986 phối màu, 359.888 SKU và dòng tồn kho, 33 danh mục. Đối chiếu: DB dev 1.500 sản phẩm |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, 20 luồng CPU, cấu hình mặc định (`shared_buffers` 128 MB, `work_mem` 4 MB). `pgbench -c 4 -j 4 -T 15`, p95 lấy từ log từng lần chạy. 2026-12-20 |

Tái hiện:

```bash
docker compose -f infra/docker/docker-compose.yml up -d
# DB riêng để không đụng dữ liệu dev
docker exec strideshop-postgres-1 psql -U app -d strideshop -c "CREATE DATABASE strideshop_perf"
cd backend && SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:55432/strideshop_perf SERVER_PORT=8091 \
  STRIDESHOP_SEED_PRODUCTS=15000 ./mvnw spring-boot:run -Dspring-boot.run.profiles=local,seed   # ~3 phút
cd .. && docker exec strideshop-postgres-1 psql -U app -d strideshop_perf -c "VACUUM ANALYZE"
docker exec -i strideshop-postgres-1 psql -U app -d strideshop_perf < docs/perf/search.sql   # cách A so với B
bash docs/perf/search-bench/run.sh strideshop_perf                                           # B và C dưới tải
```

## 1. Tìm theo gì, so khớp thế nào

Mỗi phối màu có một **tài liệu tìm kiếm**: tên sản phẩm, dòng, tên màu, nhãn màu tiếng Việt ("Đen", "Xanh dương"), tên mọi danh mục trên đường đi ("Nam Giày Giày chạy bộ"), môn ("Chạy bộ"). Bỏ dấu bằng `unaccent` rồi viết thường, **cả lúc lập lẫn lúc tìm** (D-10). `unaccent` đổi đúng cả "Đ" → "d".

Hai cách so khớp đã thử:

- **Trigram trên cả tài liệu** (`'runer' <% document`): chịu được gõ sai ("runer" khớp "runner" với điểm 0,625, ngưỡng 0,6). Nhưng từ ngắn, phổ biến ("bo", "giay") khớp gần hết tài liệu, và mỗi dòng khớp phải tính lại điểm: chậm khi tập lớn.
- **Full-text trên từ đã bỏ dấu + từ điển để sửa lỗi gõ**: từ gõ đúng tra thẳng index `tsvector` (giao danh sách, không tính điểm). Từ gõ sai được đổi trước sang từ gần nhất trong bảng từ (`search_bench.word`, 15.073 từ, index trigram): "runer" → "runner", 0,4 ms. Đây là cách tài liệu `pg_trgm` gợi ý ("a separate table of unique words").

## 2. Ba cách lưu, kết quả

| Cách | Lưu gì thêm | Làm mới |
|---|---|---|
| **A** | Không gì: dựng tài liệu ngay trong câu tìm | — |
| **B** | Materialized view `document` (tài liệu + size còn hàng), index trigram GIN và GiST; lọc, đếm vẫn đọc bảng `catalog` | 2,0 s (`REFRESH … CONCURRENTLY`) |
| **C** | Bảng hẹp `listing` đủ mọi cột để lọc và sắp (danh mục, giới tính, dòng, môn, màu, size còn hàng, giá, đang bán), `tsvector`, mảng khóa facet (`gender:MEN`, `size:42`…), bảng từ | ~1,2 s dựng lại |

Cách A loại ngay: một lần tìm "aero runer" mất **1.574 ms**, vì dựng tài liệu cho cả 44.986 phối màu. B và C dưới tải (ms, p95; một "danh sách" là 3 câu ở B: trang 48 thẻ, đếm, facet; 2 câu ở C: trang, đếm + facet):

| Kịch bản | Số phối màu khớp | B | **C** | C ở 1.500 sản phẩm |
|---|---|---|---|---|
| l1 Danh mục gốc `men`, chưa chọn gì | 14.357 | 213 | **140** ❌ | 18 |
| l2 `men-shoes` + đen + size 42 (D-9) | 8.950 → 1.546 | 138 | **75** ✅ | 13 |
| l3 Tìm "aero runer" (gõ sai) | 404 | 114 | **10** ✅ | 6 |
| l4 Tìm "giay chay bo" + đen | — | 749 | **45** ✅ | 10 |
| l6 Tìm "giay" (một chữ, rất rộng) | 27.301 | — | **224** ❌ | 24 |
| l5 Cả cửa hàng (web không có trang này) | 43.641 | 427 | 299 | 32 |
| Gợi ý "aer" (8 sản phẩm) | — | 41 | **2** ✅ | 2 |
| Gợi ý "giay ch" | — | 23 | — | — |

Đo riêng từng câu (`pgbench -r`) ở C, danh mục gốc: trang 17 ms, đếm + facet 74 ms. Ở B, đếm size còn hàng bằng cách join 360.000 SKU với tồn kho mỗi lần đã tốn 170–330 ms, nên size còn hàng phải nằm sẵn trong bảng của `search`.

## 3. Điều đã học

- **Tìm thì nhanh, đếm mới tốn.** Index chỉ giúp tìm dòng khớp; đếm facet thì luôn phải đi qua mọi dòng khớp. 14.000 dòng × ~12 khóa mỗi dòng ≈ 170.000 giá trị phải gom nhóm. Search engine (OpenSearch) làm việc này nhanh hơn vì lưu theo cột.
- Đếm size còn hàng không thể join bảng tồn kho mỗi lần: phải lưu sẵn, chấp nhận trễ.
- Planner ước tính sai 50 lần (297 so với 14.357 dòng) khi DB vừa seed chưa `ANALYZE`; đo phải chạy `VACUUM ANALYZE` trước.
- Đừng tin `EXPLAIN ANALYZE` cho thời gian của câu nhiều dòng: đo thời gian từng dòng làm câu facet chậm gấp 2–3 lần; dùng `pgbench`.

## 4. Lựa chọn

Ngưỡng **không đạt** ở hai trường hợp tập kết quả lớn, nên theo kế hoạch đây là quyết định của chủ dự án. Các lựa chọn và quyết định ghi ở [ADR-0017](../adr/0017-search-in-postgresql.md).

**Quyết định (2026-12-20)**: cách C trong PostgreSQL, kèm cache 60 giây cho số đếm trang không có từ khóa (ADR-0017 Accepted). Cài đặt ở SRCH-02: migration V34 (`search.listing`, `search.word`) theo đúng bảng `listing`, `word` của `search-bench/setup.sql`; danh sách vẫn đọc bảng thật, chỉ khớp chữ và facet đọc chỉ mục.

## 5. Gợi ý khi gõ với câu thật (SRCH-03)

Câu của `ProductSuggestionJdbcAdapter` trên V34, 15.000 sản phẩm (`strideshop_perf`), pgbench 4 kết nối × 15 giây. Chạy lại: `bash docs/perf/search-bench/suggest/run.sh strideshop_perf` (DB đã có V34 và chỉ mục đã dựng: chạy app trỏ vào DB đó một lần).

| Gõ | Bản đầu: join sang catalog trước khi chọn | Bản cuối: chọn trên chỉ mục, rồi mới kiểm lại 16 dòng |
|---|---|---|
| `gi` (khớp ~27.000 phối màu) | p95 117 ms ❌ | p95 30 ms ✅ |
| `den` | 60 ms ❌ | 14 ms ✅ |
| `giay ch` | 41 ms | 14 ms |
| `aer` | 23 ms | 10 ms |
| `aero tr` | 18 ms | 9 ms |

- Bản đầu join từng dòng khớp sang `catalog.colorway` chỉ để lấy `sort_order`, `sold_count` (`EXPLAIN`: 27.301 lần tra `pk_colorway`, 140.000 buffer). V34 đưa hai cột đó vào `search.listing`; DISTINCT ON và sắp xếp chạy hết trên chỉ mục, catalog chỉ còn 16 lần tra.
- Qua HTTP (app trên máy dev, 200 request nối tiếp mỗi chữ): `gi` p95 47 ms, `aer` 31 ms, `giay ch` 35 ms, `den` 30 ms. Ngưỡng FR-SRCH-07 là 200 ms; trên staging còn cộng mạng và nginx, đo lại ở QA cuối M6.
- Dựng chỉ mục lần đầu ở 15.000 sản phẩm: 5,3 giây (44.986 dòng); các lần sau chỉ ghi dòng đổi.
