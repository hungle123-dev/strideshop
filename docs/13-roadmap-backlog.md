# 13 — Lộ trình, backlog và quy trình làm việc

| | |
|---|---|
| **Đọc trước** | [G2.02 Scrum & Kanban](file:///D:/LearningSE/Lessons/gd2-quy-trinh/02-scrum-kanban.md), [G2.05 Ước lượng](file:///D:/LearningSE/Lessons/gd2-quy-trinh/05-uoc-luong.md), [G10.03 Trade-off & tech debt](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/03-trade-off-tech-debt.md), [G10.04 AI coding tools](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/04-ai-coding-tools.md) |

## 1. Quy trình

- **Scrumban cá nhân**: sprint 2 tuần (~25 giờ), board GitHub Projects: `Backlog → Ready → In progress (WIP ≤ 2) → Review → Done`.
- Mỗi story là 1 GitHub Issue, có mã (`CART-02`), link tới FR, acceptance criteria, ước lượng story point (Fibonacci 1, 2, 3, 5, 8; > 8 thì tách).
- Cuối sprint: demo cho chính mình (quay video 2 phút), retro 3 câu (giữ / bỏ / thử), cập nhật velocity.

## 2. Các mốc (Milestones)

Mỗi mốc kết thúc bằng **một bản chạy được** và một tag Git.

| Mốc | Mục tiêu | Đầu ra chính | Bài học trọng tâm | Ước lượng |
|---|---|---|---|---|
| **M0** Nền móng domain | Domain thuần Java, TDD, không framework | `Money`, `Product/Colorway/Sku`, `StockItem`, `OrderStatus`, `PricingRule` + 100% test; repo, CI build | G0.01–G0.07, G1.01–G1.05, G3.01, G5.01–G5.02 | 2 sprint |
| **M1** Catalog & PLP (backend) | Spring Boot + Postgres + Flyway, API catalog, lọc/sort/phân trang, seed 1.500 sp | `/products`, `/products/{code}`, `/categories/tree`; EXPLAIN tối ưu | G2.03–G2.04, G4.01, G4.03–G4.05, G4.08 | 3 sprint (ban đầu 2) |
| **M2** Frontend shop | Next.js: Home, PLP (filter ↔ URL), PDP, mini-cart; Cart API | Duyệt và thêm giỏ được trên web | G0.16, ADR-0004 | 3 sprint (ban đầu 2) |
| **M3** Checkout & Order | Reserve tồn kho, idempotency, Stripe test, webhook, state machine, job hết hạn | Mua được hàng end-to-end; test concurrency pass | G4.06, G4.07, G4.12, G0.15, G3.05 | 3 sprint |
| **M4** Tài khoản & chất lượng | Đăng ký/đăng nhập, gộp giỏ, lịch sử/hủy đơn có hoàn tiền, staff xử lý đơn (API); Playwright | E2E-01..05 xanh | G5.03–G5.06, G8.02 | 4 sprint (ban đầu 2) |
| **M5** Triển khai | Docker, CI/CD, staging (sau basic auth), Admin cơ bản, màn hình đơn cho staff | URL staging; deploy tự động; admin CRUD | G6.01–G6.04, G6.06 | 4 sprint (ban đầu 2) |
| **M6** Sự kiện & tìm kiếm | Outbox + RabbitMQ, email đơn hàng, tra cứu đơn guest, tìm kiếm + facet + gợi ý (PostgreSQL, đo trước khi nghĩ tới OpenSearch), wishlist | Event không mất khi app chết; tìm được hàng | G3.08, G4.09, G4.11, G9.05 | 4 sprint (ban đầu 3) |
| **AI-1** Tìm kiếm ngữ nghĩa & RAG | Bộ eval retrieval, embedding + pgvector, hybrid search, agent-service Python, RAG chính sách | Bảng ablation; AI hỏng thì tìm kiếm tự về full-text | chưa có bài trong Lessons | 3 sprint |
| **M6b** Khuyến mãi, đánh giá, trả hàng | Mã giảm giá, review có duyệt, trả hàng cả đơn, import CSV (tách khỏi M6, [m6-plan Q-1](sprints/m6-plan.md#21-phạm-vi-và-lựa-chọn-của-chủ-dự-án)) | Áp mã không vượt lượt dưới tải; khách trả hàng được hoàn tiền | viết khi tới mốc | 3 sprint |
| **M7** Bảo mật | Rate limit, lockout, xác thực email, OAuth Google, audit log, OWASP checklist, threat model, security scan, a11y | Báo cáo threat model; CI scan sạch | G8.01–G8.06, G9.04 | 3 sprint (ban đầu 1–2) |
| **AI-2** Agent cho khách | MCP server, agent mua sắm và chăm sóc khách, đề xuất rồi khách xác nhận, eval agent, red team | 0 lần ghi dữ liệu không qua xác nhận trong bộ red team | G8.03, G8.06, G9.04 | 4 sprint |
| **M8** Quy mô & độ tin cậy | Metrics/tracing/SLO/alert; Drop + waiting room; load test; loyalty, dashboard doanh thu | Báo cáo load test; dashboard Grafana | G7.01–G7.05, G9.01–G9.06 | 4 sprint (ban đầu 3) |
| **AI-3** Agent vận hành | Agent phân tích doanh thu (chỉ đọc), tóm tắt đánh giá, thí nghiệm multi-agent | Mỗi con số trong báo cáo dẫn về truy vấn | chưa có bài trong Lessons | 3 sprint |
| **M9** Nâng cao (tùy chọn) | Tách service search/notification, Kubernetes, Terraform | Chạy trên kind/k3d; IaC | G3.08, G6.05 | 2+ sprint |

Cột "Bài học trọng tâm" chỉ nêu tên bài; bài nào áp vào story nào của StrideShop xem [16 Bản đồ bài học](16-lesson-map.md).

**MVP = M0 → M5** (~18 sprint ≈ 9 tháng với 10–15 giờ/tuần; ước lượng đầu là 13 sprint). Sau MVP mới làm M6+. Các mốc trong bảng xếp theo thứ tự làm: M6 → AI-1 → M6b → M7 → AI-2 → M8 → AI-3 → M9.

> **Kế hoạch chi tiết và retro M0** (✅ xong, 3 sprint, `v0.1.0`/`v0.1.1`): [sprints/m0-plan.md](sprints/m0-plan.md)
>
> **Kế hoạch chi tiết và retro M1** (✅ xong, 3 sprint, `v0.2.0`): [sprints/m1-plan.md](sprints/m1-plan.md)
>
> **Kế hoạch chi tiết và retro M2** (✅ xong, 3 sprint, `v0.3.0`): [sprints/m2-plan.md](sprints/m2-plan.md)
>
> **Kế hoạch chi tiết và retro M3** (✅ xong, 3 sprint, `v0.4.0`): [sprints/m3-plan.md](sprints/m3-plan.md)
>
> **Kế hoạch chi tiết và retro M4** (✅ xong, 4 sprint, `v0.5.0`): [sprints/m4-plan.md](sprints/m4-plan.md)
>
> **Kế hoạch chi tiết và retro M5** (✅ xong, 4 sprint, `v0.6.0`): [sprints/m5-plan.md](sprints/m5-plan.md)
>
> **Kế hoạch và retro M6** (Sprint 21–24, v0.7.0) · [Kết quả](sprints/m6-plan.md)
>
> **Lộ trình sau M6** (📋 định hướng: story, thứ tự, điều kiện xong của từng mốc tới M9): [sprints/roadmap-m6b-m9.md](sprints/roadmap-m6b-m9.md)

## 3. Epic và story (backlog ban đầu)

### EPIC-0: Thiết lập (M0)
| Story | Mô tả | SP |
|---|---|---|
| INF-01 | Tạo monorepo, `.gitignore`, README, LICENSE, `.editorconfig` | 1 |
| INF-02 | Maven project Java 21, Spotless, JaCoCo, ArchUnit | 2 |
| INF-03 | GitHub Actions: build + test cho PR | 2 |
| DOM-01 | `Money` value object (cộng, trừ, nhân, so sánh, cùng currency) | 2 |
| DOM-02 | `Product`, `Colorway`, `Sku` + bất biến (sale < list, publish rules) | 3 |
| DOM-03 | `StockItem` reserve/release/commit/adjust | 3 |
| DOM-04 | `OrderStatus` state machine + `Order` aggregate | 5 |
| DOM-05 | `PricingRule` chain (subtotal, promo, shipping) → `PriceBreakdown` | 5 |

### EPIC-1: Catalog (M1)
| Story | Mô tả | FR | SP |
|---|---|---|---|
| INF-05 | Khung Spring Boot, profile cấu hình, ADR-0006 (phiên bản Spring Boot) | — | 2 |
| INF-06 | Testcontainers + Failsafe trong CI, ArchUnit phân tầng | NFR-MAINT-01 | 2 |
| INF-07 | Đổi cấu trúc + cách viết backend cho gọn ([ADR-0007](adr/0007-lean-hexagonal-style.md)) | NFR-MAINT-01 | 3 |
| CAT-01 | Docker Compose Postgres + Flyway V1 catalog | — | 2 |
| CAT-02 | JPA mapping + repository + Testcontainers test | CAT-02..04 | 5 |
| CAT-03 | GET `/categories/tree` | CAT-01 | 2 |
| CAT-04 | GET `/products/{code}` (PDP) | CAT-02..08 | 3 |
| CAT-05 | GET `/products` lọc gender/category/color/price + sort + page | SRCH-01..03 | 8 |
| CAT-06 | Lọc theo size còn hàng | SRCH-02 | 3 |
| CAT-07 | Seed generator 1.500 sp; đo & thêm index; ghi `docs/perf/plp-query.md` | NFR-PERF-01 | 5 |
| CAT-08 | Error handling `ProblemDetail` + springdoc OpenAPI | — | 3 |
| INV-01 | Flyway V2 inventory + repository; spike conditional UPDATE + test concurrency | CAT-04, NFR-CONS-01 | 5 |
| REL-02 | Phát hành `v0.2.0`, retro M1 | — | 1 |

### EPIC-2: Storefront (M2)
| Story | Mô tả | SP |
|---|---|---|
| DISC-01 | Khảo sát Cart/Checkout/Account (bổ sung OBS, FR, BD ở 01–02) trước khi làm Cart API | 2 |
| WEB-01 | Khởi tạo Next.js, Tailwind, shadcn, layout Header/Footer, sinh types từ OpenAPI | 3 |
| WEB-02 | Mega menu từ category tree | 3 |
| WEB-03 | PLP: grid `ProductCard`, phân trang | 5 |
| WEB-04 | FilterPanel + sort đồng bộ URL (desktop 5; mobile sheet 3 co giãn) | 8 |
| WEB-05 | PDP: gallery, ColorSwatches, SizeSelector, metadata | 6 |
| WEB-06 | Home: banner, lối vào danh mục, dải hàng mới | 2 |
| WEB-07 | JSON-LD + sitemap (co giãn, tách từ WEB-05) | 2 |
| WEB-08 | Ảnh SVG giữ chỗ cho dữ liệu seed | 2 |
| CART-01 | Cart API (guest cookie) + `/cart/count` (ước lượng lại từ 5) | 8 |
| CART-02 | Add to Bag + mini-cart (optimistic) + trang Cart | 5 |
| REL-03 | Phát hành `v0.3.0`, retro M2 | 1 |

> Từ DISC-01 cho các mốc sau: dọn giỏ guest quá 30 ngày (job, M5); FR-CART-04 gộp giỏ (M4); FR-CART-05 cảnh báo ở giỏ (M4, DISC-02).

### EPIC-3: Checkout (M3)
| Story | Mô tả | FR | SP |
|---|---|---|---|
| ORD-01 | Flyway ordering (inventory đã có từ INV-01 ở M1) | — | 2 |
| ORD-02 | `/checkout/quote` tính giá server | CHK-09, CHK-10 | 3 |
| ORD-03 | Reserve all-or-nothing + test concurrency | CHK-02, CHK-03 | 8 |
| ORD-04 | Idempotency-Key filter | CHK-05 | 5 |
| ORD-05 | Tạo đơn + PaymentIntent Stripe | CHK-06 | 5 |
| ORD-06 | Webhook Stripe: xác thực, dedupe, PAID, commit | CHK-07, CHK-08 | 5 |
| ORD-07 | Job hết hạn reservation (ShedLock) + đơn thay thế cùng giỏ (BD-09, DISC-02) | CHK-04 | 5 |
| ARCH-01 | Chốt bản đồ bounded context ([ADR-0011](adr/0011-bounded-contexts.md)); tách module `payment` khỏi `ordering`: `Payment` + `PaymentAttempt`, schema `payment` V14, port cổng trung lập ([ADR-0012](adr/0012-payment-module.md)) | — (BD-10, BD-11, BD-16) | 8 |
| WEB-10 | UI Checkout 3 bước, đặt đơn COD | CHK-01 | 5 |
| WEB-11 | Nhập thẻ (Stripe Elements) + trang xác nhận | CHK-01 | 3 |

> DISC-02 (2026-12-12, [m3-plan §2.1](sprints/m3-plan.md#21-disc-02--nghiệp-vụ-checkout-và-thanh-toán)) cho các mốc sau: CART-03 / FR-CART-05 (M4), `expectedTotal` + `PRICE_CHANGED` BD-12 (M4), staff hủy đơn đang xử lý / giao thất bại FR-ORD-09 (M4), trả hàng cả đơn FR-ORD-10 (nay M6b), tra cứu đơn guest che bớt thông tin BD-15 (nay M6).

### Từ M4
Story viết chi tiết trong kế hoạch từng mốc (§2), không chép lại ở đây. Các mốc sau M6: [lộ trình](sprints/roadmap-m6b-m9.md).

Epic là nhóm tính năng, không phải module. Tính năng nằm ở bounded context sở hữu nghiệp vụ của nó ([ADR-0011](adr/0011-bounded-contexts.md)): Account & Auth ở `identity`; Wishlist ở `cart` (context Shopping); màn hình Admin/staff ở `restapi` của từng module (`/api/v1/admin/**`), không có module `admin`; đối soát giao dịch ở `payment`, kiểm kê ở `inventory`.

## 4. Việc ngoài kế hoạch mốc

Sửa sau deep review mang mã `REV-xx`; ca lỗi và cách sửa ở [reviews/](reviews/README.md).

| Story | Nội dung | Khi nào |
|---|---|---|
| REV-01…REV-03 | Sửa sau review trong M3 | M3 ([m3-plan](sprints/m3-plan.md)) |
| REV-04 | Dọn code thừa, gom thứ tự khóa kho về một chỗ | M4 ([m4-plan](sprints/m4-plan.md)) |
| REV-05 | Sửa sau review M4 | M5 ([m5-plan](sprints/m5-plan.md)) |
| REV-06 | Review toàn dự án sau `v0.6.0`: deadlock khi hủy và đặt lại, "Bán chạy" không đếm đơn thật, dọn code thừa, đồng bộ docs | Trước M6 ([review](reviews/2026-12-17-whole-project.md)) |
| REV-07 | Mỗi cơ chế một bài toán trong giỏ, checkout, đơn | M6 ([m6-plan](sprints/m6-plan.md#rev-07--sửa-theo-review-luồng-và-kỹ-thuật-38-sp-thêm-giữa-sprint)) |
| REV-08 | Hoàn tiền chỉ ghi xong khi cổng báo xong, nợ hoàn tiền tới muộn lưu DB, rate limit ở nginx, giỏ báo hàng của đơn chưa trả vừa về, báo giá kiểm kho, khóa idempotency bỏ dở | M6 ([m6-plan](sprints/m6-plan.md#rev-08--sửa-theo-deep-review-sau-rev-07-13-sp-thêm-giữa-sprint)) |

## 5. Nợ kỹ thuật (Tech debt register)

Ghi lại khi cố tình đi tắt, để không quên trả.

**Còn nợ**

| ID | Mô tả | Lý do chấp nhận | Trả khi |
|---|---|---|---|
| TD-01 | PLP và tìm kiếm dùng PostgreSQL thay vì search engine. SRCH-01 đã đo: đạt ngưỡng ở quy mô hiện tại; ở 15.000 sản phẩm, số đếm facet của danh mục gốc (140 ms, đã có cache 60 giây) và từ khóa một chữ rất rộng (224 ms) vượt ngưỡng 100 ms ([perf/search.md](perf/search.md)). Chọn ở [ADR-0017](adr/0017-search-in-postgresql.md) | Không thêm dịch vụ, vừa máy staging 4 GB; chỉ mục `search.listing` trễ tối đa 1 phút | Khi cửa hàng tiến tới khoảng 10.000 sản phẩm, hoặc cần sắp theo độ liên quan, nhiều bộ lọc hơn: đo lại rồi chọn giữa giảm phạm vi (ADR-0017 phương án 2) và OpenSearch |
| TD-03 | Admin dùng chung app Next.js | Tiết kiệm thời gian | Khi cần |
| TD-05 | `Order.place` không tự gọi `PromoCode.redeem`; hai aggregate phải được điều phối ở application layer trong cùng transaction | Domain các module không được phụ thuộc nhau | M6b, cùng API mã giảm giá (M3 plan D-9) |
| TD-12 | Chỉ có cổng thẻ Stripe. Stripe không nhận tài khoản doanh nghiệp Việt Nam, còn khách Việt chủ yếu trả bằng chuyển khoản QR (VietQR, đối soát qua SePay/Casso theo nội dung chuyển khoản) hoặc ví/cổng nội địa (MoMo, VNPay, ZaloPay: chuyển trang + IPN có chữ ký HMAC). Luồng giữ nguyên (tạo yêu cầu thanh toán → khách trả ở nơi khác → bên kia báo về có chữ ký → dedupe → `PAID`), chỉ cần thêm adapter sau `PaymentProviderPort` của module `payment` và endpoint nhận IPN; mô hình nhiều lần thử (`PaymentAttempt`, ARCH-01) đã chứa được kiểu mã QR hết hạn rồi tạo lại ([ADR-0012](adr/0012-payment-module.md)). VietQR khác ở chỗ: không hủy được yêu cầu (tiền vẫn về sau khi đơn hết hạn, BD-10 phải nới), khách có thể chuyển sai số tiền/nội dung, hoàn tiền thủ công | Portfolio chạy test mode; Stripe có công cụ test tốt (`stripe listen`, thẻ test) để học luồng webhook chuẩn (M3 plan D-4) | Sau MVP (M6+), chủ dự án chọn mốc: thêm VNPay sandbox hoặc VietQR, kèm ADR chọn cổng và sửa BD-10/BD-11 cho kiểu không hủy được |
| TD-13 | Chưa có bounded context Fulfillment: trạng thái giao hàng (`PROCESSING`, `SHIPPED`, `DELIVERED`) và `tracking_no` nằm trong `Order` của `ordering` | M3–M5 chỉ có staff bấm đổi trạng thái tay, chưa có đơn vị vận chuyển nên chưa có mô hình riêng (vận đơn, lần giao, giao thất bại) | Khi tích hợp đơn vị giao hàng (GHN): tách module `fulfillment` với port nói chuyện với hãng vận chuyển, `ordering` nghe sự kiện giao hàng ([ADR-0011](adr/0011-bounded-contexts.md)) |
| TD-24 | `/v3/api-docs` mở ở mọi profile, không cần đăng nhập ([review M4](reviews/2026-12-15-m4.md) R-5). Swagger UI thì chỉ còn bật ở `local` | nginx ở staging không chuyển đường này ra internet | Khi có production: tắt, hoặc chỉ cho `ADMIN` |
| TD-28 | File trong kho ảnh không bao giờ bị xóa (ADM-02): ảnh đã gỡ khỏi phối màu, và ảnh tải lên rồi không gắn vào đâu | Đơn cũ chụp lại URL ảnh nên không xóa ngay lúc gỡ được; ảnh tối đa 5 MB và chỉ `ADMIN` tải lên nên tăng chậm | Khi kho gần hết hạn mức miễn phí (R2: 10 GB): job xóa file không còn ở `colorway_image` lẫn `order_line` |
| TD-29 | Chưa có màn hình quản lý danh mục (WEB-15): tạo, sửa, ẩn danh mục phải gọi API `/admin/categories` qua Swagger | Kế hoạch WEB-15 chỉ gồm sản phẩm; cây danh mục hiếm khi đổi | Khi shop cần đổi menu thường xuyên, hoặc chọn làm trong kế hoạch M6 |
| TD-30 | Ba chỗ lộ thông tin hoặc lệch tài khoản, thấy ở deep review REV-08: đơn của thành viên lấy email từ form chứ không từ tài khoản (gõ sai thì email đơn đi chỗ khác); đăng ký trả `EMAIL_TAKEN` nên dò được email nào đã có tài khoản; quên mật khẩu trả lời nhanh hơn khi email không có (không gửi mail) | Không mất tiền hay hàng; rate limit nginx (REV-08) làm việc dò chậm lại. Cần cân với trải nghiệm (báo trùng email là điều khách mong) | M7, threat model |
| TD-31 | Deploy không chép `infra/staging/` lên máy chủ: sửa script, compose hay cấu hình nginx thì phải chép tay (runbook §3). Ngày 20/12/2026 máy chủ thiếu `retention.py` và chạy cấu hình nginx chưa có giới hạn tra cứu đơn của ORD-13 | Mỗi lần chép tay chỉ mất vài phút, nhưng quên thì không có gì báo | Khi sửa `infra/staging/` lần tới: job deploy so checksum từng file với máy chủ và báo lệch, hoặc chép luôn |

**Đã trả** (giữ lại để biết vì sao code như bây giờ)

| ID | Mô tả | Lý do chấp nhận | Trả khi |
|---|---|---|---|
| TD-02 | ~~Việc phụ sau khi đơn commit (dọn giỏ, xác nhận đơn, đếm số bán) chạy `@Async` trong bộ nhớ: app tắt đúng lúc đó thì mất. Xác nhận đơn hiện chỉ ghi log, chưa gửi email~~ — **xong ở EVT-01 (2026-12-17): `common.outbox_event` ghi cùng transaction với đơn, giao ít nhất một lần, bên nhận tự chặn trùng ([ADR-0014](adr/0014-transactional-outbox.md)). Email thật là NOTI-01** | Chưa có outbox; đơn, tiền, kho không bị ảnh hưởng vì nằm trong transaction | M6 (outbox) |
| TD-04 | ~~`main` chỉ được bảo vệ bằng hook pre-push local, không bắt buộc CI xanh trước khi gộp~~ — **xong ở REPO-01 (2026-12-19)**: repo public, branch protection bắt buộc PR, sáu check xanh, lịch sử thẳng, cấm force push và xóa, áp cả admin ([10 §1](10-devops.md#1-quy-trình-git)) | GitHub không có branch protection cho repo private gói Free | M6, REPO-01 |
| TD-06 | ~~Chưa có cách dựng lại aggregate từ DB~~ — **đã có từ INF-07**: mọi aggregate có `rehydrate` + `@Builder` ([ADR-0007](adr/0007-lean-hexagonal-style.md)); còn lại là viết adapter cho từng module | M0 chưa có persistence | M1 (CAT-02, INV-01), M2–M3 cho module còn lại |
| TD-07 | ~~Thanh toán thành công tới muộn (webhook sau khi reservation hết hạn, đơn đã `EXPIRED`) không được xử lý: `EXPIRED → PAID` không hợp lệ, khách bị trừ tiền nhưng đơn không có cờ hoàn tiền~~ — **lưới an toàn xong ở ORD-06**: webhook gặp đơn `EXPIRED`/`CANCELLED` thì hoàn toàn bộ, `Payment` `REFUNDED`; phần chặn từ gốc **xong ở ORD-07**: job hỏi cổng, hủy PaymentIntent rồi mới nhả hàng; Stripe báo đã thu thì ghi nhận `PAID` | M0 chưa có thanh toán thật | M3: DISC-02 chốt BD-10 (job chỉ hết hạn khi tiền không thể về) + BD-11 (lưới an toàn: hoàn tự động, không `EXPIRED → PAID`), [ADR-0010](adr/0010-late-payment.md); làm ở ORD-06, ORD-07 |
| TD-08 | ~~Lỗi optimistic lock (hai tab cùng sửa một giỏ, `cart.cart.version`) chưa được `GlobalExceptionHandler` đổi thành 409, client nhận 500~~ — **đã xử lý ở M3 (TD-08)**: `GlobalExceptionHandler` đổi `OptimisticLockingFailureException` thành 409 `CONCURRENT_MODIFICATION` | CART-01 chỉ làm phạm vi giỏ guest | M3 (cùng lúc với checkout, cũng cần 409 cho xung đột) |
| TD-09 | ~~PDP/PLP không tồn tại trả nội dung 404 + `noindex` nhưng mã HTTP 200: với Cache Components, phần đọc tham số nằm trong `<Suspense>` nên trang đã stream trước khi `notFound()`~~ **Đã trả (WEB-18)**: `proxy.ts` kiểm mã sản phẩm qua `/products/cards`, danh mục qua cây, trước khi stream tài liệu; thiếu thì rewrite sang `/missing` với mã 404. API lỗi hoặc chậm quá 1,5 giây thì để trang tự xử lý như trước, không trả nhầm 404 | Next.js 16 bắt buộc đọc dữ liệu request trong Suspense; `noindex` đủ cho M2 | Xong |
| TD-10 | ~~Domain event đã được tạo (`Order` gọi `registerEvent`: `OrderPlacedEvent`, `OrderPaidEvent`…) nhưng chưa nơi nào phát (`pullDomainEvents()` không ai gọi). Phản ứng phụ giữa module đang là lời gọi trực tiếp: đặt đơn COD gọi `cart.ClearCartUseCase` trong `PlaceOrderService`, trái khuyến nghị docs/04 §4 "module cần phản ứng thì nghe domain event". Phân loại đã chốt: hỏi dữ liệu và lệnh phải thành công cùng đơn (giữ hàng, trừ kho) **vẫn gọi trực tiếp**; phản ứng phụ (xóa giỏ, sau này email, điểm thành viên) chuyển sang event~~ — **đã xử lý ở ORD-06**: `DomainEventPublisher` + `OrderEventsListener` | ORD-03 chưa có hạ tầng phát event; một chỗ dùng chưa đáng dựng | M3 (ORD-06): phát event trong cùng app sau khi lưu aggregate; listener ở **`ordering/infrastructure/event`** nghe `OrderPlacedEvent` (COD) và `OrderPaidEvent` (thẻ) bằng `@TransactionalEventListener(AFTER_COMMIT)` rồi gọi `cart.application.ClearCartUseCase`; chuyển luôn nhánh COD. Listener không đặt ở `cart`: `cart` nghe `ordering.domain.event` trong khi `ordering` đã gọi `cart.application` thì hai module phụ thuộc vòng, `ArchitectureTest.modules_have_no_dependency_cycles` chặn. Outbox + broker vẫn ở M6 (TD-02) |
| TD-11 | ~~Mã đơn `SS-YYYY-NNNNNN` lấy số từ một sequence chung, `MAXVALUE 999999`, **không** quay về 1 mỗi năm: năm chỉ là nhãn (giờ Việt Nam, `strideshop.ordering.business-zone`). Đơn thứ 1.000.000 làm `nextval` lỗi, không đặt được đơn nào~~ **Đã trả (ORD-12)**: bảng `ordering.order_number_counter`, mỗi năm đếm lại từ 1, lấy số trong transaction đặt đơn sau khi khóa tồn kho ([05](05-database-design.md)) | Dữ liệu demo còn xa ngưỡng; đặt lại sequence theo năm cần khóa hoặc bảng đếm theo năm, chưa đáng ở M3 | Xong |
| TD-14 | ~~Lưu response của `Idempotency-Key` nằm ngoài transaction đặt đơn. App chết, hoặc DB lỗi, đúng giữa lúc đơn commit và lúc lưu: key kẹt `IN_PROGRESS` tới 24 giờ, khách gửi lại chỉ nhận 409 chứ không nhận lại được mã đơn (không ra đơn thứ hai)~~ — **xong ở EVT-01: `OrderPlacer` lưu câu trả lời cho key ở bước cuối, cùng commit với đơn** | Xác suất rất thấp; REV-03 đã bảo đảm khách đang chờ vẫn nhận 201 | Khi làm outbox (M6): đánh dấu key trong cùng transaction với đơn |
| TD-15 | ~~Gọi Stripe có timeout từng lần (3 s kết nối, 10 s đọc) nhưng không có hạn tổng: cộng 2 lần thử lại thì một lời gọi có thể mất khoảng 30 giây. Job hết hạn xử lý 50 đơn lần lượt khi Stripe chậm có thể chạy quá khóa 5 phút~~ **Đã trả (PAY-01)**: đọc 8 s, thử lại 1 lần, hạn tổng `worstCallTime()` 22,5 s in ra lúc khởi động; job hết hạn và job hoàn tiền dừng lô sau `WORK_BUDGET` 4 phút (khóa 5 phút), phần còn lại lượt sau làm | Chưa gặp; hai lần chạy chồng nhau vẫn an toàn nhờ `@Version` | Xong |
| TD-16 | ~~`OrderEventsListener` sửa giỏ rồi mới gửi xác nhận trong cùng một lượt: sửa giỏ lỗi (409 vì tab khác đang sửa) thì không gửi xác nhận~~ — **xong ở EVT-01: mỗi việc một bên nhận (`cart-cleanup`, `order-confirmation`, `sales-count`), bên này lỗi chỉ bên này được gọi lại** | M3 xác nhận chỉ là ghi log (D-8) | M6, cùng email thật: tách hai việc, hoặc outbox |
| TD-17 | ~~Giỏ được xóa hết dòng sau khi đơn commit: khách kịp thêm món khác trong khoảng đó (vài mili giây) thì món mới mất theo~~ **Đã trả (CART-05)**: event mang số lượng từng SKU của đơn, giỏ chỉ trừ đúng phần đó | Hiếm; chưa mất đơn, khách thêm lại được | Xong |
| TD-18 | ~~Hai tab cùng đặt **COD** từ một giỏ thành hai đơn. BD-09 và `uk_orders_pending_cart` chỉ chặn đơn chờ trả tiền (thẻ)~~ **Đã trả (ORD-11, m4-plan D-10)**: đơn lưu phiên bản giỏ, `uk_orders_cart_version` cho mỗi trạng thái giỏ một đơn còn hiệu lực → 409 `CART_ALREADY_ORDERED`. Khóa dòng giỏ như dự định ban đầu không đủ: hàng rời giỏ sau commit | Chưa có luật nghiệp vụ cho COD; staff gọi xác nhận trước khi giao | Xong |
| TD-19 | ~~`Payment`, `PaymentAttempt` mang `createdAt`, `updatedAt` trong domain dù không luật nào đọc, chỉ để lưu~~ **Đã trả (PAY-01)**: entity kế thừa `AuditEntity`; danh sách lần thử do bảng `payment` sở hữu nên thêm hay đổi lần thử vẫn đặt lại `payment.updated_at` (có IT) | Chuyển sang `AuditEntity` thì `payment.updated_at` không đổi khi chỉ lần thử thay đổi, phải kiểm lại từng trường hợp; chưa gây hại | Xong |
| TD-20 | ~~`identity.session`, `identity.refresh_token` không được dọn: mỗi lần đổi token thêm một dòng (người dùng cả ngày khoảng vài chục dòng)~~ **Đã trả (CART-06)**: job đêm xóa phiên kết thúc quá 30 ngày cùng token; V25 thêm `ix_refresh_token_session_id` ([perf/session-cleanup.md](perf/session-cleanup.md)) | Dữ liệu còn nhỏ; token đã dùng của phiên **còn sống** thì không được xóa | Xong |
| TD-21 | ~~Khách vãng lai đặt đơn **thẻ** chưa trả, rồi đăng nhập vào tài khoản **đã có giỏ**: giỏ vãng lai bị xóa khi gộp nên đơn chờ không còn giỏ nào khớp. Đặt lại thì đơn cũ không bị thay (BD-09), giữ hàng tới hết 15 phút; trả đơn cũ thì hàng đã mua vẫn còn trong giỏ~~ — **hết ở REV-07**: hàng rời giỏ lúc đặt, BD-09 bỏ. Hệ quả nhỏ còn lại ở ADR-0016 (đơn hết hạn của giỏ đã gộp thì hàng không về đâu) hết ở REV-08: `cart.merged_cart` đưa hàng về giỏ tài khoản | Hiếm, không mất tiền hay mất hàng | Xong |
| TD-22 | ~~Khách vãng lai **chưa có giỏ** bấm "Thêm vào giỏ" hai lần thật nhanh: cả hai request đi khi chưa có cookie `cart_id`, server tạo hai giỏ, trình duyệt giữ giỏ của response về sau nên mất một món | Có từ CART-01/CART-02, lộ ra khi viết E2E cho CART-05. Cần bấm lại trong khoảng 0,1 giây; số trên mini-cart tự về đúng số server đang giữ~~ | **Xong ở REV-07**: mọi lượt ghi giỏ của một tab đi lần lượt (`scope: { id: 'cart' }` của TanStack Query) | Xong |
| TD-23 | ~~Job hoàn tiền (ORD-09, [ADR-0013](adr/0013-refund-on-cancel.md)) thử lại mỗi phút, không lùi thời gian, và không biết khi nào thì dừng. (1) Idempotency key của Stripe chỉ có hiệu lực 24 giờ: nếu Stripe hoàn xong mà ghi `REFUNDED` lỗi suốt hơn 24 giờ, lần gọi lại bị từ chối (`charge_already_refunded`) và khoản đó bị thử mãi. (2) Khoản lỗi mãi (ví dụ đổi cổng giữa chừng) nằm đầu lô; nhiều hơn 50 khoản như vậy thì các khoản sau không tới lượt~~ **Đã trả (PAY-01, REV-08)**: `charge_already_refunded` coi là đã hoàn từ REV-08; V33 thêm số lần hỏng và `refund_retry_after` cho cả nợ hoàn lẫn tiền về muộn, lùi 1 phút → 24 giờ, từ lần thứ 6 ghi log lỗi `payment.refund.stuck` | Cả hai cần lỗi kéo dài nhiều giờ; log `payment.refund.retry.failed` ghi từng lần | Xong |
| TD-25 | ~~Danh sách đơn cho staff (`GET /admin/orders`) sắp theo `placed_at` trên cả bảng `orders`, lọc `status` không có index, mỗi trang thêm một câu `count(*)` ([review M4](reviews/2026-12-15-m4.md) R-4)~~ **Đã trả (WEB-16)**: đo với 50.000 đơn ([perf/staff-orders.md](perf/staff-orders.md)), trang đầu ~20 ms nên chưa cần index; trang cuối mất gần 1 giây vì cộng số lượng cho cả đơn bị bỏ qua, đã viết lại câu SQL | | Xem lại index khi có khoảng 500.000 đơn |
| TD-26 | ~~INF-12 đã có script bảo vệ 10 phiên bản gần nhất, digest triển khai, rollback, tag image và tag Git, nhưng chưa có quyền và lịch chạy trên staging~~ **Đã trả (20/12/2026)**: token riêng có `read:packages` và `delete:packages` ở `~/.ghcr-retention.env` (0600); lần đầu xóa 23 bản cũ; cron của `deploy` chạy `--apply` 3h15 sáng Chủ nhật ([runbook](runbooks/staging.md)) | | Xong |
| TD-27 | ~~Lighthouse CI chưa chặn PR: [perf/web-vitals.md](perf/web-vitals.md) hẹn ở M5 nhưng kế hoạch M5 không có story nào làm~~ **Đã trả (WEB-18)**: job E2E chạy Lighthouse ở PR có đổi `frontend/`, trung vị Performance ≥ 85 cho PLP và PDP ([perf/m6-staging.md](perf/m6-staging.md)) | Đã có số đo tay làm mốc; M5 dồn sức cho staging và trang quản trị | Xong |

## 6. Dùng AI coding tools có kiểm soát

- Dùng AI để: sinh boilerplate (DTO, mapper), gợi ý test case biên, review PR, giải thích lỗi.
- **Tự viết** (không nhờ AI viết hộ): domain logic M0, reserve tồn kho, idempotency — đây là phần cần hiểu sâu để phỏng vấn.
- Mọi code AI sinh ra phải có test và được đọc hiểu từng dòng trước khi merge ([G10.04](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/04-ai-coding-tools.md)).

## 7. Đầu ra cho portfolio

- [ ] README có ảnh chụp, link demo, sơ đồ kiến trúc, cách chạy local bằng 1 lệnh.
- [ ] `docs/` đầy đủ (bộ này) + ADR.
- [ ] Báo cáo load test "500 người tranh 10 đôi — 0 oversell".
- [ ] Video demo 3 phút.
- [ ] Bài viết blog: "Mình chống oversell trong flash sale thế nào".

## Sau phát hành · UX-02

Áp dụng Concept A trên desktop và mobile cho cửa hàng, tài khoản, thanh toán và quản trị. Giữ các luồng mua và xử lý đơn. Kiểm tra hai lối mua trên banner, ảnh theo danh mục và màu, 320 ảnh WebP trên R2 qua ADM-02, tương thích URL cũ, bố cục 320/390/1440 px và các hành trình E2E hiện có. Xem quy ước ở [07 §9](07-frontend.md#9-thiết-kế-giao-diện).

## Sau phát hành · UX-03

Đối chiếu 37 mẫu Concept A cho điện thoại và desktop, chỉnh điều hướng, danh sách, chi tiết, giỏ, thanh toán, tài khoản và quản trị. Thêm 16 sản phẩm mẫu bằng công cụ quản trị. Nghiệm thu bằng kiểm tra tìm kiếm với bàn phím, bố cục ở 320/390/1440 px, ảnh R2 và Stripe test từ thẻ bị từ chối tới trả thành công. Giữ các trường và thao tác nghiệp vụ.
