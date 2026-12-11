# Kế hoạch M1 — Catalog & PLP (backend)

| | |
|---|---|
| **Mục tiêu M1** | Domain M0 chạy được trong Spring Boot + PostgreSQL: API catalog (cây danh mục, PDP, PLP có lọc/sắp xếp/phân trang) trên 1.500 sản phẩm seed, đo được hiệu năng truy vấn PLP |
| **Lịch** | 3 sprint × 2 tuần (Sprint 4–6, ~25 giờ/sprint). Roadmap ban đầu ghi 2 sprint; backlog thực tế 42 SP nên cần 3 (xem §3, §7) |
| **Velocity dùng để lập kế hoạch** | 12–13 SP/sprint — **ước lượng theo giờ làm của người**, không dùng tốc độ M0 (xem [retro M0 §6.1](m0-plan.md#61-số-liệu)) |
| **Phiên bản** | `0.2.0-SNAPSHOT` → tag `v0.2.0` khi xong M1 |
| **Trạng thái** | ✅ Xong — `v0.2.0` (2026-12-11). Sprint 4 ✅ (INF-05, CAT-01, INF-06, INF-07, CAT-02), Sprint 5 ✅ (CAT-08, CAT-03, INV-01, CAT-04), Sprint 6 ✅ (CAT-07, CAT-05, CAT-06, REL-02) |

## 1. Tiêu chí hoàn thành M1 (Exit criteria)

- [x] `docker compose up` + `./mvnw spring-boot:run -Dspring-boot.run.profiles=local,seed` chạy được API với dữ liệu seed (profile `seed` bật bộ sinh dữ liệu, xem CAT-07).
- [x] Flyway migration cho `catalog` và `inventory`; schema khớp [05 §3](../05-database-design.md#3-ddl-các-bảng-quan-trọng).
- [x] Endpoint `GET /api/v1/categories/tree`, `GET /api/v1/products/{colorwayCode}`, `GET /api/v1/products` đúng [06 §2, §4.1](../06-api-design.md#2-phân-trang-lọc-sắp-xếp); OpenAPI sinh tự động.
- [x] Lỗi trả `application/problem+json` có `code` ổn định; mỗi mã lỗi mới có test.
- [x] Integration test dùng PostgreSQL thật (Testcontainers), chạy trong CI.
- [x] Spike reserve bằng conditional UPDATE: test 100 luồng tranh 10 đôi → đúng 10 thành công, 0 oversell (giảm rủi ro cho M3).
- [x] `docs/perf/plp-query.md`: `EXPLAIN (ANALYZE, BUFFERS)` trước/sau index trên ~36.000 SKU; p95 truy vấn PLP < 100 ms ở DB (nền cho NFR-PERF-01).
- [x] Domain vẫn không phụ thuộc framework (ArchUnit); luật phân tầng `infrastructure → application → domain` được kiểm tra.
- [x] Coverage ≥ 80% (unit + integration gộp), mutation domain ≥ 80%.
- [x] Ma trận truy vết [02 §8](../02-srs.md#8-ma-trận-truy-vết-mẫu) cập nhật mức *Đầy đủ* cho FR-CAT-01..04, FR-CAT-08, FR-SRCH-01..03 (lọc size của FR-SRCH-02 có thể dời sang M2, xem §7).
- [x] Tag `v0.2.0`, CHANGELOG, retro M1 (retro còn là bản nháp, §8).

## 2. Quyết định cần chốt đầu M1

Mỗi quyết định khó đảo ngược thành một ADR trong story tương ứng.

| # | Câu hỏi | Đề xuất | Ghi ở |
|---|---|---|---|
| D-1 | Spring Boot 3.5 hay 4.x? Docs (04, README) đang ghi "3.x" | **4.x bản ổn định mới nhất** lúc bắt đầu: hỗ trợ JUnit 6 (đang dùng), Jakarta EE 11, Jackson 3; 3.5 sắp hết hỗ trợ OSS. Kiểm tra springdoc, Testcontainers, Flyway có bản tương thích trước khi chốt | ADR-0006 (INF-05) |
| D-2 | Dựng lại aggregate từ DB thế nào (TD-06)? | ~~Factory `restore(...)` public trên từng aggregate~~ → **chốt ở INF-07**: `private static rehydrate(...)` có Lombok `@Builder`, adapter ở `infrastructure` gọi `X.builder()…build()`; không JPA annotation trong domain | [ADR-0007](../adr/0007-a1a-code-style.md) (INF-07) |
| D-3 | PLP cần lọc "size còn hàng" → phải đọc cả bảng catalog và inventory, trái với nguyên tắc "không JOIN chéo module" ([05 §1](../05-database-design.md#1-nguyên-tắc)) | Truy vấn PLP đặt trong module **`search`** như một read model (CQRS): được **đọc** bảng của `catalog` và `inventory`, không ghi. Đây là ngoại lệ có chủ đích, ghi thành TD-01 mở rộng; M6 thay bằng OpenSearch | ✅ [ADR-0008](../adr/0008-search-read-model.md) (CAT-05) |
| D-4 | Một schema hay schema riêng mỗi module? | Schema PostgreSQL riêng: `catalog`, `inventory` — ranh giới module nhìn thấy được ở DB, quyền truy cập tách được sau này | ghi chú trong 05 (CAT-02) |
| D-5 | Tiền tệ (BD-05) | **VND** (`currency char(3) DEFAULT 'VND'`), số nguyên đồng | 02 §7 |

## 3. Tổng quan

| Sprint | Mục tiêu | Story | SP |
|---|---|---|---|
| 4 | Spring Boot + Postgres chạy, catalog ghi/đọc được | INF-05, CAT-01 (3), INF-06 (1), INF-07 (3, thêm giữa sprint), CAT-02 | 15 |
| 5 | Tồn kho có DB, API đọc catalog đầu tiên | INV-01, CAT-08, CAT-03, CAT-04 | 13 |
| 6 | PLP đầy đủ, đo hiệu năng, phát hành `v0.2.0` | CAT-07, CAT-05, REL-02 (+ CAT-06 nếu kịp) | 14 (+3) |

Tổng 45 SP (42 ban đầu + INF-07), nhỉnh hơn 3 × 13. CAT-06 là phần **co giãn**: làm trong Sprint 6 nếu còn thời gian, không thì là story đầu tiên của M2 (xem §7).

Thứ tự phụ thuộc:

```
INF-05 ─► CAT-01 ─► INF-06 ─► CAT-02 ─┬─► CAT-08 ─► CAT-03 ─► CAT-04 ─┐
                                      └─► INV-01 ──────────────────────┴─► CAT-07 ─► CAT-05 ─► REL-02
                                                                                          └─► CAT-06 (co giãn)
```

---

## 4. Sprint 4 — "Domain gặp database"

**Sprint goal**: ứng dụng Spring Boot khởi động được trên PostgreSQL, lưu và đọc lại được một `Product` đầy đủ qua repository, có integration test chạy trong CI.

**Đọc trước**: [G4.03 Spring Boot](file:///D:/LearningSE/Lessons/gd4-backend/03-spring-boot.md), [G4.08 Migration](file:///D:/LearningSE/Lessons/gd4-backend/08-migration.md), [G5.03 Testcontainers](file:///D:/LearningSE/Lessons/gd5-kiem-thu/03-integration-test.md), [14 §2, §5.4](../14-backend-structure-conventions.md).

### INF-05 — Khung Spring Boot (2 SP) ✅

> Xong: Spring Boot 4.2.0 ([ADR-0006](../adr/0006-spring-boot-4.md)), `application.yml` + profile `local`/`test`, `ClockConfig`, Actuator `health`/`info`, virtual threads. `application-test.yml` đặt ở `src/test/resources` (chỉ dùng cho test).


- Chốt D-1, viết ADR-0006; cập nhật tech stack ở [04](../04-architecture.md) và [docs/README](../README.md).
- `pom.xml`: parent `spring-boot-starter-parent`, version `0.2.0-SNAPSHOT`; giữ nguyên Spotless, JaCoCo, PIT, ArchUnit.
- `StrideShopApplication`, `application.yml` (mọi giá trị nhạy cảm từ biến môi trường), `application-local.yml`, `application-test.yml`.
- `ClockConfig` (bean `Clock` — domain nhận `now` từ đây; nay ở `common/config`).
- Actuator `health` + `info`.
- Acceptance: `./mvnw verify` xanh; test `contextLoads` khởi động context; domain M0 không đổi dòng nào.

### CAT-01 — Docker Compose Postgres + Flyway V1 catalog (2 → 3 SP) ✅

> Xong: `V1__catalog.sql` (schema `catalog`, 6 bảng, constraint khớp domain), compose ở cổng `55432` (máy dev đã có PostgreSQL ở 5432 và 5433), profile `local`. **Phạm vi tăng**: thêm Flyway khiến context cần DB, nên Testcontainers (`@IntegrationTest`, `PostgresTestcontainer`) và Failsafe (`*IT`) được kéo từ INF-06 sang; `CatalogSchemaIT` kiểm tra 13 constraint + cascade. INF-06 còn lại 1 SP.


- `infra/docker/docker-compose.yml`: `postgres:16-alpine` có healthcheck ([10 §3](../10-devops.md#3-docker-compose-local)).
- `db/migration/V1__catalog.sql`: schema `catalog` với `category`, `product` (thêm `description`), `colorway`, `colorway_image`, `colorway_badge`, `sku` theo [05 §3](../05-database-design.md#3-ddl-các-bảng-quan-trọng); constraint đặt tên theo [14 §5.6](../14-backend-structure-conventions.md#56-database).
- README: cách chạy local bằng Docker Compose.
- FR: FR-CAT-01..04 (schema).

### INF-06 — Integration test trong CI (2 → 1 SP) ✅

> Xong: luật ArchUnit phân tầng (sau này viết lại ở INF-07). Gộp thêm: quy ước null-check, Lombok, lý do tách JPA trong [14 §5.2–5.3](../14-backend-structure-conventions.md#52-domain); bỏ 6 `requireNonNull` thừa trong domain.

> Testcontainers + Failsafe đã làm trong CAT-01; JaCoCo đã tính cả IT (cùng file `jacoco.exec`). Còn lại: luật ArchUnit phân tầng và xác nhận báo cáo IT được upload trong CI.


- Testcontainers PostgreSQL 16 + Failsafe (`*IT.java` chạy ở `verify`); base class trong `test/.../support/` dùng chung container (singleton) cho nhanh.
- JaCoCo gộp kết quả unit + IT trước khi kiểm tra ngưỡng 80%.
- ArchUnit: luật phân tầng ([14 §7](../14-backend-structure-conventions.md#7-công-cụ-kiểm-tra-tự-động)); domain không phụ thuộc `application`/`infrastructure`.
- Acceptance: một `FlywayMigrationIT` chạy migration trên container trong job `verify` của GitHub Actions.

### INF-07 — Đổi cấu trúc backend theo khuôn A1A-T-Pro (3 SP) ✅

> Thêm giữa sprint. Bản CAT-02 đầu tiên (nhánh đã bỏ) sinh nhiều lớp phụ theo kiểu DDD "sách giáo khoa" (`restore` 12 tham số, mapper static, `ConstraintViolations`), khó đọc. Quyết định theo khuôn module `ems` + `common` của A1A-T-Pro ([ADR-0007](../adr/0007-a1a-code-style.md)).

- Package `domain/{model,event,exception,service}`; `common/` thay `shared/`; aggregate class + Lombok, `rehydrate` + `@Builder`; id `UUID`; exception riêng từng lỗi; event `…Event` qua `AggregateRoot`.
- ArchUnit viết lại theo kiểu `EmsArchitectureTest` (6 luật), bỏ fixture test; Spotless AOSP.
- [14](../14-backend-structure-conventions.md) viết lại; docs 03, 04 khớp theo.
- Acceptance: không đổi nghiệp vụ — 347 unit + 21 IT xanh, JaCoCo ≥ 80%, PIT 96%.

### CAT-02 — JPA mapping + repository cho Product (5 SP) ✅

> Xong: `Product.description` + `describe()`, aggregate `Category` (slug = slug cha + "-" + tên, path = path cha + "/" + tên), `AuditEntity`, 4 JPA entity + 2 adapter tự map. `ddl-auto: validate`, `open-in-view: false`, batch fetch 50. IT so `xmin` của từng dòng để chứng minh lưu lại chỉ ghi dòng đổi. Domain chưa mang `version` nên khoá lạc quan giữa hai request chưa có tác dụng: để M5 (admin sửa sản phẩm, `If-Match`).


- Chốt D-4; trả TD-06 cho `Product` (dựng lại qua `Product.builder()`, đã có từ INF-07).
- Domain: thêm `description` (FR-CAT-02); `Category` aggregate (cây, `slug`, materialized `path`).
- `catalog/application/port/driven/ProductRepositoryPort`, `CategoryRepositoryPort`.
- `catalog/infrastructure/persistence/{entity,repository}`: `ProductJpaEntity`, `ColorwayJpaEntity`, `SkuJpaEntity`, `CategoryJpaEntity` (bảng gốc extends `common.jpa.entity.AuditEntity`; mẫu ở [15 §4](../15-backend-code-templates.md#4-tầng-infrastructure)), Spring Data repository.
- `catalog/infrastructure/adapter/ProductPersistenceAdapter`, `CategoryPersistenceAdapter`: tự map entity ↔ domain.
- Acceptance:
  - IT: lưu Product có 2 colorway × 3 size → đọc lại bằng `findBySlug`/`findByColorwayCode` → bằng nhau về mọi trường, kể cả badge, ảnh, giá sale.
  - Lưu lại sau khi sửa chỉ `UPDATE` dòng đổi, không xoá rồi chèn lại colorway/SKU.
  - Domain vẫn không có annotation JPA (ArchUnit).
  - Bắt trùng `slug`/mã colorway ở use case tạo sản phẩm (M5), không làm ở CAT-02.

**Demo cuối sprint**: `docker compose up`, chạy app, IT xanh trên CI; mở DB thấy schema `catalog`.

---

## 5. Sprint 5 — "API đọc catalog"

**Sprint goal**: client gọi được cây danh mục và trang chi tiết sản phẩm, lỗi đúng chuẩn ProblemDetail; tồn kho được lưu trong DB và reserve đồng thời không oversell.

**Đọc trước**: [G4.01 REST](file:///D:/LearningSE/Lessons/gd4-backend/01-rest.md), [G4.06 Transaction](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md), [G4.07 Locking](file:///D:/LearningSE/Lessons/gd4-backend/07-locking-db.md), [ADR-0005](../adr/0005-inventory-reservation.md), [06](../06-api-design.md).

### INV-01 — Tồn kho trong DB + spike conditional UPDATE (5 SP) ✅

> Xong: `V2__inventory.sql` (bảng `reservation` để M3), `ReserveStockUseCase` (UPDATE có điều kiện qua `StockReservationJdbcAdapter`, sắp SKU, báo đủ mọi dòng thiếu rồi rollback), `GetAvailabilityUseCase.levelsOf(skuIds)` trả `IN_STOCK`/`OUT` dạng chuỗi. Spike đạt: 10/100, không deadlock; bỏ bước sắp SKU thì PostgreSQL báo deadlock — [docs/perf/reserve-spike.md](../perf/reserve-spike.md). Lệch kế hoạch: phần lõi do AI viết theo yêu cầu, bạn review.


- `V2__inventory.sql`: schema `inventory` với `stock_item` (có `CHECK (on_hand - reserved >= 0)`) và `inventory_movement`.
- `inventory/application/port/driven/StockItemRepositoryPort` + adapter JPA; use case `GetAvailabilityUseCase.availabilityOf(colorway SKUs)` cho catalog dùng.
- **Spike** (rủi ro lớn nhất của M3, [05 §5](../05-database-design.md#5-concurrency-cho-tồn-kho-trái-tim-của-hệ-thống)): `reserve` bằng `UPDATE … WHERE on_hand - reserved >= :qty`, nhiều dòng theo thứ tự `sku_id` trong một transaction.
- Acceptance:
  - IT concurrency: 100 virtual thread cùng reserve 1 đôi trên SKU còn 10 → đúng 10 thành công, `reserved = 10`, không deadlock.
  - Hai đơn tranh 2 SKU theo thứ tự ngược nhau → không deadlock (nhờ sắp xếp).
  - Kết quả và số đo ghi vào `docs/perf/reserve-spike.md`; không cần API ở M1.
- FR/NFR: FR-CAT-04, NFR-CONS-01 (mức DB).

### CAT-08 — Lỗi ProblemDetail + OpenAPI (3 SP) ✅

> Xong: `GlobalExceptionHandler` kế thừa `ResponseEntityExceptionHandler` để lỗi của Spring MVC (JSON hỏng, sai kiểu, sai method…) cũng ra problem+json có `code`; status suy từ nhánh exception, bảng ở [06 §3](../06-api-design.md#3-định-dạng-lỗi). `RequestIdFilter` + MDC (log có `[requestId]`). springdoc 3.2.1: `/v3/api-docs` mọi profile, Swagger UI chỉ profile `local`. Test: `GlobalExceptionHandlerTest` (`@WebMvcTest`, 15 exception nghiệp vụ + lỗi kỹ thuật), `StrideShopApplicationIT`.


- `common/web/GlobalExceptionHandler`: `DomainException` → 4xx + `code`; lỗi validate → 400 `VALIDATION_FAILED` kèm danh sách field; lỗi khác → 500 không lộ stack trace.
- `RequestIdFilter`: header `X-Request-Id` (NFR-OBS-01, phần tối thiểu).
- springdoc-openapi: `/v3/api-docs`, Swagger UI ở profile `local`.
- Acceptance: test MockMvc cho từng mã lỗi; [06 §3](../06-api-design.md#3-định-dạng-lỗi) có bảng mã lỗi → HTTP status.

### CAT-03 — `GET /api/v1/categories/tree` (2 SP) ✅

> Xong: `CategoryQueryUseCase.getTree()` (đặt tên theo khuôn A1A thay cho `GetCategoryTreeQuery`) đọc mọi danh mục một lần rồi dựng cây trong bộ nhớ; anh em sắp theo `sort_order`, bằng nhau theo tên. Response mẫu ở [06 §4.1](../06-api-design.md#41-public--catalog--search). Cache Redis để M6.

- Use case trả cây lồng nhau theo `sort_order`.
- Acceptance: cây 3 cấp (Gender › Category › Sub-category) đúng thứ tự; danh mục rỗng vẫn trả về; `Cache-Control: max-age=300`.
- FR: FR-CAT-01.

### CAT-04 — `GET /api/v1/products/{colorwayCode}` — PDP (3 SP) ✅

> Xong: `ProductQueryUseCase.getByColorwayCode` + `ProductController`; mức tồn kho lấy qua `GetAvailabilityUseCase` của inventory (lần đầu một module gọi module khác, qua `application`); `common/application/dto/MoneyView` cho tiền. Response mẫu ở [06 §4.1](../06-api-design.md#41-public--catalog--search). Không cache HTTP vì tồn kho đổi liên tục.


- Trả product + colorway hiện tại + các colorway khác (mã, tên màu, ảnh đầu) + size kèm trạng thái `IN_STOCK`/`OUT` (lấy qua use case `GetAvailabilityUseCase` của inventory) + giá list/sale/% giảm + badge.
- Acceptance:
  - Mã không tồn tại hoặc product chưa `PUBLISHED` → 404 `PRODUCT_NOT_FOUND`.
  - % giảm khớp `Money.discountPercentFrom` (FR-CAT-08).
  - Size sắp theo `sortOrder` (39 < 40 < 40⅔).
- FR: FR-CAT-02..04, FR-CAT-07 (badge), FR-CAT-08. Ngưỡng "LOW" (FR-CAT-06) để M3.

**Demo cuối sprint**: gọi PDP bằng Swagger UI; chạy IT concurrency, xem 10/100 thành công.

---

## 6. Sprint 6 — "PLP và hiệu năng"

**Sprint goal**: PLP lọc/sắp xếp/phân trang đúng trên 1.500 sản phẩm, có số đo EXPLAIN trước/sau index; phát hành `v0.2.0`.

**Đọc trước**: [G4.04 SQL](file:///D:/LearningSE/Lessons/gd4-backend/04-sql.md), [G4.05 Index](file:///D:/LearningSE/Lessons/gd4-backend/05-index.md), [05 §4](../05-database-design.md#4-index-cho-truy-vấn-plp).

### CAT-07 — Seed 1.500 sản phẩm + đo & thêm index (5 SP) ✅

- Bộ sinh dữ liệu giả (profile `local`, có seed cố định để lặp lại được): ~1.500 product × 3 colorway × 8 size ≈ 36.000 SKU, kèm tồn kho (có SKU hết hàng), giá sale, badge, `sold_count`.
- Không dùng tên/ảnh thương hiệu thật.
- Chạy `EXPLAIN (ANALYZE, BUFFERS)` cho 4–5 truy vấn PLP điển hình **trước** khi thêm index → thêm index ở [05 §4](../05-database-design.md#4-index-cho-truy-vấn-plp) bằng migration `V3__plp_indexes.sql` → đo lại.
- Ghi `docs/perf/plp-query.md`. Có thể làm phần đo sau CAT-05 nếu query chưa xong.
- NFR: NFR-PERF-01 (phần DB).
- **Kết quả**: seed nằm ở `devseed/` theo khuôn `dataseed` của A1A (`DevDataSeedService` + `SeedDatabasePort` + `JdbcSeedDatabaseAdapter`, `DevSeedRunner` chạy ở profile `seed`, `strideshop.seed.products`, `strideshop.seed.random-seed`), sinh qua domain nên dữ liệu luôn hợp lệ; 1.500 product / 4.454 colorway / 35.632 SKU trong ~18 s. Đo 7 truy vấn: viết lại dạng CTE "lấy id trang trước" đưa Q1 từ 16,95 → 2,57 ms; `V3__plp_indexes.sql` chỉ thêm 1 index biểu thức giá hiệu lực (index `sold_count` và GIN `color_families` đã thử, planner không dùng → bỏ). pgbench p95: Q1 3,3 ms, Q4 7,6 ms — xa ngưỡng 100 ms. Chi tiết [plp-query.md](../perf/plp-query.md).

### CAT-05 — `GET /api/v1/products` — PLP (8 SP) ✅

- Chốt D-3, viết ADR-0008. Truy vấn trong module `search` (read model SQL).
- Lọc: `category` (cả cây con, theo `path`), `gender`, `color` (OR trong filter), `priceMin`/`priceMax` theo giá hiệu lực, `sport`, `line`, `onSale`; giữa các filter là AND.
- Sắp xếp `price_asc`, `price_desc`, `newest`, `top_sellers`; luôn thêm `id` làm khóa phụ để thứ tự ổn định giữa các trang.
- Phân trang `page`/`size` (mặc định 48, tối đa 96); trả `totalElements`, `totalPages`; response đúng [06 §2](../06-api-design.md#2-phân-trang-lọc-sắp-xếp) (chưa có `facets`).
- Chỉ trả product `PUBLISHED`.
- Acceptance: bảng test tham số hóa cho từng filter và từng kiểu sort trên dữ liệu seed nhỏ cố định; tham số sai (`sort=abc`, `gender=ALIEN`) → 400 `VALIDATION_FAILED`. *(Đổi khi đồng bộ A1A: `page`/`pageSize` ngoài khoảng thì kẹp lại, không 400.)*
- FR: FR-SRCH-01..03.
- **Kết quả**: module `search` (read model) — `ProductSearchController` → `ProductSearchQueryService` → `ProductListingJdbcAdapter` (SQL viết tay bằng `JdbcClient`). Tham số trang đổi tên `size` → `pageSize` vì `size` đã là size giày/áo (CAT-06); đã sửa [06 §2](../06-api-design.md#2-phân-trang-lọc-sắp-xếp). Đồng bộ A1A trước khi merge: `page` đếm từ 1, `pageSize` vượt trần thì kẹp về 96 (`UIPageRequestInput`); response bọc `UIPageResponse` (PLP) / `UIApiResponse` (cây danh mục, PDP), controller đổi View sang `uidto/response/…Response`. Test: `ProductSearchCriteriaTest`, `ProductSearchQueryServiceTest`, `ProductSearchControllerTest`, `ProductSearchIT` (bảng 23 dòng filter + bảng sort).

### CAT-06 — Lọc theo size còn hàng (3 SP) ✅

- `size=42,43`: chỉ trả colorway có **ít nhất một** size trong danh sách còn `available > 0` ([02 §5.2](../02-srs.md#52-tìm-kiếm-và-lọc-srch)).
- Acceptance: kịch bản Gherkin "Lọc kết hợp size và màu" ở 02 §5.2 thành IT.
- FR: FR-SRCH-02 (size).
- **Kết quả**: làm luôn trong CAT-05 (một `EXISTS` trên `sku` JOIN `inventory.stock_item`, `on_hand - reserved > 0`). Kịch bản Gherkin nằm trong `ProductSearchIT`.

### REL-02 — Phát hành `v0.2.0` (1 SP) ✅

- Ma trận truy vết, CHANGELOG, tag + GitHub Release, retro M1 (§8 file này), cập nhật [13](../13-roadmap-backlog.md).

**Demo cuối sprint**: gọi `GET /products?category=men-shoes&size=42&color=black&sort=price_asc` trên dữ liệu seed, so sánh thời gian trước/sau index.

---

## 7. Rủi ro và điều chỉnh phạm vi

| Rủi ro | Xử lý |
|---|---|
| Tổng 42 SP > 3 sprint × 13 | **Đường cắt**: CAT-06 (lọc size còn hàng) làm cuối cùng; nếu trễ thì dời sang đầu M2 — PLP vẫn chạy, chỉ thiếu lọc size. Tag `v0.2.0` không chờ CAT-06 |
| Thư viện chưa tương thích Spring Boot 4 (springdoc, Testcontainers…) | Kiểm tra trong INF-05 trước khi chốt ADR-0006; không được thì dùng 3.5 và ghi điều kiện nâng cấp |
| Mapping domain ↔ JPA tốn công hơn dự tính (Product 3 tầng lồng nhau) | Làm `Product` trọn vẹn trước, các aggregate khác (Order, Cart…) để tới mốc cần |
| Testcontainers chậm làm CI lâu | Dùng chung 1 container cho mọi IT; giữ job `mutation` tách riêng như M0 |
| JaCoCo < 80% khi thêm config/adapter | Gộp coverage của IT; loại trừ `StrideShopApplication` và class `@Configuration` thuần |
| DoD yêu cầu "deploy lên staging" | Chưa có staging tới M5 → tạm thay bằng "chạy local bằng Docker Compose và tự gọi API" |
| AI lại viết hộ phần cốt lõi ([retro M0 §6.4](m0-plan.md#64-cần-cải-thiện)) | Tự viết: truy vấn PLP (CAT-05) và spike reserve (INV-01). AI dùng cho boilerplate (JPA entity, DTO, mapper) và review |

## 8. Retro M1

> **Bản nháp** — Claude soạn từ số liệu; phần cảm nhận cần chủ dự án tự viết lại trước khi tag `v0.2.0`.

### 8.1. Số liệu

| | Kế hoạch | Thực tế |
|---|---|---|
| Story | 16 (45 SP) | 15 xong + REL-02 chờ tag; CAT-06 (co giãn) làm kịp |
| Test | — | 438 unit + 83 IT, coverage ≥ 80%, PIT 96% |
| PLP p95 ở DB | < 100 ms | 3,3 ms (Q1), 7,6 ms (Q4: category + size) |
| Spike reserve | 100 luồng / 10 đôi → 10 thành công | Đúng 10, 0 oversell; bỏ sắp xếp SKU tái hiện được deadlock |

### 8.2. Làm tốt

- Đo trước rồi mới thêm index: chỉ giữ 1 index thực sự được dùng, 2 index "đoán" bị loại nhờ EXPLAIN.
- IT trên PostgreSQL thật bắt được lỗi mà unit test không thấy (JPA chưa flush trước khi JDBC đọc).

### 8.3. Cần cải thiện

- PR xếp chồng (#27 → #28) bị đóng khi merge kèm `--delete-branch`; quy trình mới: merge base, `rebase --onto`, đổi base PR rồi mới xóa nhánh.
- *(Chủ dự án bổ sung: tỷ lệ tự viết / AI viết ở CAT-05 và INV-01 so với cam kết ở §7.)*

### 8.4. Mang sang M2

- Frontend M2: tham số `pageSize` (không phải `size`), `page` đếm từ 1, mọi response thành công không phân trang nằm trong `data`.
- Facet count và full-text để M6 (OpenSearch thay `ProductListingJdbcAdapter`, ADR-0008).
