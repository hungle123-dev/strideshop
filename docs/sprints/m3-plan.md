# Kế hoạch M3 — Checkout & Order

| | |
|---|---|
| **Mục tiêu M3** | Guest mua được hàng end-to-end: từ giỏ → checkout 4 bước → giữ hàng 15 phút → trả COD hoặc thẻ (Stripe test mode) → đơn `CONFIRMED_COD`/`PAID`, tồn kho trừ thật. Không oversell khi nhiều người tranh một SKU, gửi lại request không tạo đơn trùng, hết giờ thì nhả hàng |
| **Lịch** | 3 sprint × 2 tuần (Sprint 10–12, ~25 giờ/sprint), đúng roadmap ([13 §2](../13-roadmap-backlog.md)) |
| **Velocity dùng để lập kế hoạch** | 13–15 SP/sprint (M1: 15/13/14; M2: 13/15/14 + WEB-09) |
| **Phiên bản** | backend `0.4.0-SNAPSHOT`, frontend `0.4.0` → tag `v0.4.0` khi xong M3 |
| **Trạng thái** | ✅ Xong — `v0.4.0` (2026-12-14) |

## 1. Tiêu chí hoàn thành M3 (Exit criteria)

- [x] Chạy local: giỏ → `/checkout` → nhập email + địa chỉ → chọn giao hàng → chọn COD → trang xác nhận có mã `SS-YYYY-NNNNNN`; mini-cart về 0; tồn kho SKU giảm đúng số lượng.
- [x] Cùng luồng với thẻ test Stripe (`4242…`): đơn `PENDING_PAYMENT` → webhook → `PAID`, reservation được commit (`on_hand` và `reserved` cùng giảm).
- [x] **Concurrency**: IT N luồng cùng đặt SKU chỉ còn K đơn vị → đúng K đơn vị được giữ, phần còn lại nhận 409 `INSUFFICIENT_STOCK` kèm danh sách SKU thiếu; bất biến `on_hand − reserved ≥ 0` luôn đúng (NFR-CONS-01, FR-CHK-02/03).
- [x] **Idempotency**: gửi lại cùng `Idempotency-Key` + cùng body → cùng đơn, không reserve lần hai; khác body → 422; đang xử lý → 409 (FR-CHK-05).
- [x] **Webhook**: chữ ký sai → 400; cùng sự kiện gửi hai lần → trạng thái đổi một lần (FR-CHK-07/08).
- [x] **Hết hạn**: đơn thẻ không thanh toán sau 15 phút → `EXPIRED`, hàng được nhả; chạy hai instance job không nhả hai lần (FR-CHK-04). Tiền đã thu thì job không hết hạn đơn mà chuyển `PAID` (BD-10).
- [x] **Đặt lại từ cùng giỏ**: đơn thẻ đang chờ bị hủy (`CANCELLED`, lý do "superseded"), hàng được nhả trước khi giữ cho đơn mới (BD-09).
- [x] Tổng tiền chỉ tính ở server; request đặt hàng không có giá (FR-CHK-09); phí ship theo ngưỡng (FR-CHK-10).
- [x] Không secret nào trong repo; CI không cần tài khoản Stripe.
- [x] Ma trận truy vết [02 §8](../02-srs.md#8-ma-trận-truy-vết-mẫu): FR-CHK-01..10, FR-ORD-01..03 mức *Đầy đủ* (FR-CHK-07 phần email ghi rõ mức đạt, xem D-8). FR-CART-05 dời M4 (DISC-02).
- [x] CI xanh (verify, mutation, frontend); JaCoCo ≥ 80%, PIT domain ≥ 80%.
- [x] Tag `v0.4.0`, CHANGELOG, retro M3.

## 2. Quyết định cần chốt đầu M3

| # | Câu hỏi | Đề xuất | Ghi ở |
|---|---|---|---|
| D-1 ✅ | Lưu reservation ở đâu? `V2__inventory.sql` mới có `stock_item` + `inventory_movement`, chưa có bảng reservation nên job hết hạn và webhook không biết nhả/commit dòng nào | Thêm `inventory.reservation` (`id`, `order_id` UNIQUE, `status`, `expires_at`) + `inventory.reservation_line` (`sku_id`, `quantity`), index `(status, expires_at)` cho job. Aggregate `Reservation` (DOM-07) có sẵn, chỉ viết adapter (trả TD-06 cho inventory) | 05, ORD-01 |
| D-2 ✅ | Sinh mã đơn `SS-YYYY-NNNNNN` thế nào? | Một PostgreSQL `SEQUENCE ordering.order_number_seq`, năm lấy từ `Clock` (UTC). Số không reset theo năm (đơn giản, vẫn duy nhất); `OrderNumber` (DOM-06) giữ định dạng | 05, ORD-01 |
| D-3 ✅ | Lưu `Idempotency-Key` ở đâu, phạm vi nào? | Bảng `common.idempotency_key` (`key`, `endpoint`, `request_hash`, `status` IN_PROGRESS/DONE, `response_status`, `response_body jsonb`, `created_at`), khóa chính `(key, endpoint)`. Filter ở `common/infrastructure/web`, chỉ bật cho endpoint có đánh dấu (annotation). Chưa dùng Redis (M5). Xóa key > 24 h chung job với ORD-07 | 05, 06, ORD-04 |
| D-4 ✅ | Stripe: SDK hay gọi HTTP tay? Key ở đâu? CI không có tài khoản thì sao? | **`stripe-java`** sau port `PaymentGatewayPort` (ordering, driven). Key qua env `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY` (không commit, `.env.example` để trống). Không có key → adapter giả (`FakePaymentGateway`, profile `local`/test) trả `clientSecret` giả; IT webhook tự ký payload bằng secret test. Webhook local qua `stripe listen --forward-to localhost:8081/api/v1/webhooks/stripe`. **Chủ dự án tự tạo tài khoản Stripe test** và lấy key | 06, 11, ORD-05 |
| D-5 ✅ | Phí ship và phương thức giao hàng | Cấu hình `strideshop.pricing.shipping.free-threshold` = 2.000.000 ₫, `flat-fee` = 30.000 ₫ (đổi được, không viết cứng). M3 chỉ có `STANDARD`; `EXPRESS` để sau. "Member miễn phí ship" (FR-CHK-10) chờ M4 có đăng nhập | 02, ORD-02 |
| D-6 ✅ | Giỏ xử lý ra sao khi đặt hàng? | Giỏ **giữ nguyên** tới khi đơn `CONFIRMED_COD` hoặc `PAID`; lúc đó `cart` (infrastructure) nghe `OrderPlacedEvent`/`OrderPaidEvent` của `ordering` và xóa giỏ. Thanh toán thất bại/hết hạn → khách vẫn còn giỏ để thử lại | 03, ORD-03 |
| D-7 ✅ | Thanh toán tới muộn (TD-07): webhook `succeeded` khi đơn đã `EXPIRED` | Hai lớp: (1) job ORD-07 **hủy PaymentIntent trước** rồi mới `expire`; Stripe báo đã `succeeded` thì không expire mà xử lý như thanh toán thành công. (2) Webhook gặp đơn `EXPIRED`/`CANCELLED` → gọi refund qua `PaymentGatewayPort`, ghi `payment.refund_status`, log cảnh báo; không đổi trạng thái đơn. Không re-reserve (hàng có thể đã bán). *DISC-02 giữ hướng này, nói rõ thêm*: PaymentIntent đang `processing` thì job để lần sau; hủy không được cũng để lần sau; refund đổi `Payment` sang `REFUNDED` thay vì cột `refund_status` (BD-10, BD-11, [docs/03 §4.2](../03-domain-model.md#42-vòng-đời-thanh-toán-payment-paymentattempt)) | [ADR-0010](../adr/0010-late-payment.md), ORD-06, ORD-07 |
| D-8 ✅ | Email xác nhận (FR-CHK-07) khi M6 mới có gửi mail bất đồng bộ (FR-ORD-08) | M3 có port `OrderNotificationPort` + adapter **ghi log** (nội dung mail ra log, test kiểm tra được gọi). SMTP thật + Mailpit ở M6. Ma trận ghi FR-CHK-07 "email: Một phần" | 02 §8, ORD-06 |
| D-9 ✅ | Mã giảm giá (TD-05): plan M2 dời `/cart/promo-code` sang M6 | M3 **không** nhận mã giảm giá; `PriceCalculator` chạy chuỗi rule như cũ, `PromoCodeRule` không có mã thì bỏ qua. TD-05 dời sang M6 cùng API mã giảm giá | 13 TD-05 |
| D-10 ✅ | Trang xác nhận đọc đơn của guest thế nào khi `GET /orders/{orderNumber}` chỉ cho member? | `POST /checkout/orders` đặt cookie HttpOnly `order_access` (token ngẫu nhiên, băm lưu ở đơn, 1 giờ). Thêm `GET /checkout/orders/{orderNumber}` đọc được khi cookie khớp. Tra cứu đơn guest bằng mã + email là FR-ORD-05 (M4) | 06, ORD-05 |
| D-11 ✅ | Checkout frontend: mỗi bước một route hay một trang? | Một route `/checkout` (CSR, `noindex`), 4 bước là state cục bộ (React Hook Form + Zod), bước hiện tại ở `?step=` để back/forward đúng. Xác nhận ở `/checkout/confirmation/[orderNumber]`. Feature mới `features/ordering` trùng module backend ([ADR-0009](../adr/0009-frontend-structure.md)). Địa chỉ nhập tự do (tỉnh/quận/phường là text), chưa có API hành chính | 07, WEB-10 |
| D-12 ✅ | Đơn COD trừ kho lúc nào? ADR-0005 chỉ nói commit khi webhook thẻ thành công | **Commit ngay khi đặt** (đơn `CONFIRMED_COD` là đã bán, không có hạn 15 phút); hủy đơn COD ở M4 thì cộng lại kho (FR-ORD-06). Bổ sung vào ADR-0005 | ADR-0005, ORD-03 |

### 2.1. DISC-02 — Nghiệp vụ checkout và thanh toán

**Chốt 2026-12-12** (chủ dự án giao chọn phương án hợp lý nhất). Làm trước ORD-06, theo cách của DISC-01 ở M2. Làm hai tầng: (1) rà **xương sống** toàn hệ thống (vòng đời đơn, vòng đời tiền, guest và tài khoản, mô hình kho) để thiết kế M3 không chặn đường M4–M9; (2) chốt chi tiết cho M3. Việc không ảnh hưởng ngược lên thiết kế (giao diện admin, luật khuyến mãi, nội dung email) để tới mốc của nó.

| # | Câu hỏi | Đề xuất | Ghi ở | Làm ở |
|---|---|---|---|---|
| A1 | Một giỏ đặt nhiều đơn chờ thanh toán (thẻ không trả, quay lại đặt COD) thì đơn cũ giữ hàng chặn đơn mới | Mỗi giỏ tối đa một đơn chờ; đơn mới thay đơn cũ (`SUPERSEDED`) | BD-09 | ORD-06 (cột `cart_id`), ORD-07 |
| A2 | Tiền về sau khi đơn hết hạn (TD-07): hoàn luôn, hay kiểm kho còn thì giữ đơn? | Chặn từ gốc: job chỉ hết hạn khi tiền không thể về nữa. Lưới an toàn: tiền vẫn về thì hoàn toàn bộ, không bán lại | BD-10, BD-11, ADR-0010 | ORD-06, ORD-07 |
| A3 | 15 phút tính từ lúc nào? | Từ lúc bấm "Đặt hàng" (đúng code ORD-03); sửa câu chữ FR-CHK-02 | FR-CHK-02 | — (đã đúng) |
| A4 | FR-CART-05 là Must M3 nhưng CART-03 là phần co giãn | Dời FR-CART-05 + CART-03 sang M4; M3 đã đánh dấu dòng thiếu sau khi đặt hàng thất bại (WEB-10), giỏ không bao giờ có giá cũ (BD-08) | FR-CART-05, §1 | M4 |
| B1 | Giá đổi giữa lúc xem tóm tắt và lúc đặt | `expectedTotal` + 409 `PRICE_CHANGED` | BD-12 | M4 (trước admin sửa giá ở M5) |
| B2 | "Bước 4: xác nhận" là gì? | Bước 3 có tóm tắt + nút Đặt hàng; bước 4 chỉ là nhập thẻ; sau đó là trang xác nhận | FR-CHK-01 | WEB-11 |
| B3 | Đơn COD có email xác nhận không? | Có, khi đặt; đơn thẻ chỉ khi `PAID` | BD-13, FR-CHK-07 | ORD-06 (event) |
| B4 | Thẻ bị từ chối | Thử lại trên cùng PaymentIntent tới khi hết hạn; `payment_failed` không đổi trạng thái | BD-14 | ORD-06, WEB-11 |
| S1 | Vòng đời đơn đầy đủ (xương sống) | Thêm staff hủy `PROCESSING`/`SHIPPED` (giao thất bại), từ chối trả hàng; bảng ai được chuyển | [docs/03 §4](../03-domain-model.md#4-state-machine-đơn-hàng), FR-ORD-09, FR-ORD-10 | M4, M5 |
| S2 | Vòng đời tiền | Một đơn thẻ một `Payment`, hoàn toàn bộ, tối đa một lần; COD hoàn thủ công; chưa có hoàn/trả một phần | BD-16, [docs/03 §4.2](../03-domain-model.md#42-vòng-đời-thanh-toán-payment-paymentattempt) | ORD-06, M4, M5 |
| S3 | Guest và tài khoản | Đơn guest không tự gắn vào tài khoản; tra cứu chỉ xem, che bớt; guest hủy qua hỗ trợ | BD-15, FR-ORD-05, FR-ORD-06 | M4 |
| S4 | Mô hình kho | Một kho, không đặt trước; cộng lại kho khi hàng thật sự về kệ | BD-17 | M4 |
| C1 | p95 đặt hàng có tính thời gian gọi Stripe? | Không: đo với cổng giả, Stripe báo riêng | NFR-PERF-02 | REL-04, M5 |

Hệ quả cho Sprint 12: ORD-07 thêm BD-09 (3 → 5 SP), CART-03 sang M4. Sprint 12 = 14 SP, không còn phần co giãn.

## 3. Tổng quan

| Sprint | Mục tiêu | Story | SP |
|---|---|---|---|
| 10 | Đặt được đơn COD qua API, không oversell | ORD-01, ORD-02, ORD-03, TD-08 | 14 |
| 11 | Đặt đơn an toàn khi gửi lại; thẻ Stripe; UI checkout | ORD-04, ORD-05, WEB-10 (+ REV-01, CART-04 sau deep review) | 15 + 4 |
| 12 | Webhook, hết hạn, trang xác nhận; phát hành `v0.4.0` | ORD-06, ORD-07, WEB-11, REL-04 (+ ARCH-01, REV-02, REV-03) | 14 + 14 |

Tổng 43 SP theo kế hoạch (DISC-02: ORD-07 +2, CART-03 sang M4), cộng 4 SP sửa sau deep review (REV-01, CART-04), 8 SP ARCH-01, 3 SP REV-02 và 3 SP REV-03 = 61. So với backlog ban đầu ([13 EPIC-3](../13-roadmap-backlog.md#epic-3-checkout-m3), 39 SP):

| Thay đổi | Lý do |
|---|---|
| **ORD-03** = reserve + **tạo đơn COD** + test concurrency | Reserve cần `orderId`, tách khỏi tạo đơn thì không test đầu-cuối được; COD không cần Stripe nên làm trước |
| **ORD-05** chỉ còn phần thẻ: PaymentIntent + trả `clientSecret` | Phần tạo đơn đã ở ORD-03 |
| UI checkout đổi mã **WEB-06 → WEB-10 (5) + WEB-11 (3)** | WEB-06 đã dùng cho Home ở M2; tách Stripe Elements + xác nhận ra sau để Sprint 11 không quá tải |
| Thêm **TD-08** (1) | Retro M2 §8.4: xung đột phiên bản → 409, cần cho cả giỏ và đơn |
| ~~Thêm **CART-03** FR-CART-05 (3, co giãn)~~ → M4 | DISC-01 xếp vào M3; DISC-02 dời sang M4 vì checkout đã chặn khi thiếu hàng và Sprint 12 cần chỗ cho BD-09 |
| Thêm **REL-04** (1) | Như REL-01..03 |
| TD-07 gộp vào **ORD-06** | D-7; backlog ghi phải xử lý trước khi nhận webhook |
| TD-05 dời sang M6 | D-9 |
| Thêm **ARCH-01** (8) | Sau ORD-07: thanh toán nằm trong `ordering` làm luồng job/đặt lại/webhook khó theo dõi, và lộ trình còn cổng thứ hai (MoMo), hoàn tiền khi hủy, đối soát. Chốt bản đồ bounded context ([ADR-0011](../adr/0011-bounded-contexts.md)) và tách module `payment` ([ADR-0012](../adr/0012-payment-module.md)) trước WEB-11, khi còn ít code phụ thuộc |
| Thêm **REV-01** (3) + **CART-04** (1) | Deep review cuối Sprint 11: ORD-05 gọi Stripe trong transaction (ngược G4.06), tên thương hiệu thật trong code/seed, FR-CAT-05 chưa chặn ở API |
| Thêm **REV-02** (3) | Deep review ORD-07 + ARCH-01 trước khi merge: 9 lỗi, nặng nhất là hai đơn chờ từ một giỏ |
| Thêm **REV-03** (3) | Đo tải cho REL-04 làm treo backend |

Thứ tự phụ thuộc:

```
ORD-01 ─┬─► ORD-02 ─┐
        └───────────┴─► ORD-03 ─┬─► ORD-04 ─► ORD-05 ─► ORD-06 ─► ORD-07
TD-08 (độc lập)                 └─► WEB-10 (COD) ─────► WEB-11 (thẻ + xác nhận) ─► REL-04
(CART-03 dời M4 — DISC-02)
```

---

## 4. Sprint 10 — "Đặt được đơn"

**Sprint goal**: `POST /checkout/orders` với COD tạo đơn `CONFIRMED_COD`, giữ hàng all-or-nothing, test tranh chấp trên PostgreSQL thật.

### ORD-01 — Migration `ordering` + reservation (2 SP) ✅

- Chốt D-1, D-2. `V5__ordering.sql`: `ordering.orders` (snapshot địa chỉ, email, `payment_method`, tiền `bigint` + `currency`, `version`), `order_line` (snapshot tên, màu, size, giá — FR-ORD-02), `order_status_history`, `order_number_seq`. `V6__inventory_reservation.sql` theo D-1.
- Cập nhật [05](../05-database-design.md); thêm `ordering` vào schema Flyway, Hibernate `validate` qua.
- Acceptance: `SchemaIT` (hoặc IT hiện có) khởi động với migration mới; ràng buộc CHECK cho trạng thái và tiền không âm.
- *Làm*: địa chỉ là cột phẳng `ship_*` thay vì jsonb (ERD ban đầu) để adapter JPA tự map như `cart`; thêm CHECK `total = subtotal − discount + shipping_fee` và định dạng mã đơn ở DB; sequence `NO CYCLE` dừng ở 999999. Lịch sử trạng thái và dòng đơn khóa theo (`order_id`, `position`) cho `@ElementCollection` + `@OrderColumn`. Index job hết hạn là index **một phần** `(expires_at) WHERE status = 'ACTIVE'` thay vì `(status, expires_at)` của D-1 — đo ở [perf/reservation-expiry.md](../perf/reservation-expiry.md). `OrderingSchemaIT` kiểm 16 ràng buộc. Backend lên `0.4.0-SNAPSHOT`.

### ORD-02 — `POST /checkout/quote` (3 SP) ✅

- Use case `QuoteCheckoutUseCase`: đọc giỏ theo cookie → giá hiện tại từ `catalog` (`SkuSummaryQueryUseCase`) → `PriceCalculator` (DOM-05) với `ShippingPolicy` từ cấu hình (D-5).
- Response: dòng (giá đơn vị, thành tiền), `subtotal`, `discount`, `shipping`, `total`; giỏ rỗng → 409 `CART_EMPTY`.
- Acceptance: bảng test ngưỡng free ship (dưới/bằng/trên); `@WebMvcTest` cho controller; IT đọc giỏ thật.
- *Làm*: ArchUnit cấm `ordering.application` gọi `pricing.domain`, nên `pricing` có tầng application: `QuotePriceUseCase` (lệnh/kết quả bằng `MoneyView`), `ShippingPolicy` là bean dựng từ `PricingProperties` (`strideshop.pricing.shipping.*`, env `SHIPPING_FREE_THRESHOLD`, `SHIPPING_FLAT_FEE`). `cart` mở `CartQueryUseCase.items` (chỉ SKU + số lượng) để `ordering` tự lấy giá từ catalog một lần; `SkuSummaryView` thêm `categoryId`, `promotionExcluded` cho pricing. Ngoài `CART_EMPTY`, thêm 409 `CART_ITEM_UNAVAILABLE` khi giỏ có sản phẩm đã ngừng bán (BD-08) — không thể tính giá dòng đó, bỏ qua lặng lẽ thì đơn ORD-03 sẽ thiếu hàng. Controller đọc cookie `cart_id` trực tiếp (không dùng `CartCookie` vì ArchUnit cấm infrastructure gọi infrastructure module khác). `ShippingMethod` chỉ có `STANDARD`.

### ORD-03 — Reserve all-or-nothing + tạo đơn COD (8 SP) ✅

- `PlaceOrderUseCase` (ordering/application) điều phối trong **một transaction**: quote lại ở server → `ReserveStockUseCase` (inventory, đã có từ INV-01) → `Order.place` (DOM-04, COD tự sang `CONFIRMED_COD`) → lưu đơn + reservation. COD **commit reservation ngay** (D-12).
- Thiếu hàng → 409 `INSUFFICIENT_STOCK`, body liệt kê mọi SKU thiếu (`StockShortageException`), không giữ SKU nào (FR-CHK-03).
- Adapter: `OrderPersistenceAdapter` (JPA, tự map, trả TD-06 cho `Order`), `ReservationPersistenceAdapter`.
- `cart` nghe sự kiện đơn để xóa giỏ (D-6).
- Acceptance: `CheckoutConcurrencyIT` — 20 luồng cùng đặt SKU còn 5 → đúng 5 thành công, `reserved`/`on_hand` khớp; bất biến kiểm bằng SQL sau test. ArchUnit: `ordering` chỉ gọi `inventory.application`.
- **Phần cốt lõi**: chủ dự án tự viết thứ tự điều phối trong `PlaceOrderService` ([13 §6](../13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát)); AI viết adapter, migration, test boilerplate và giải thích từng bước.
- *Làm*: `ReserveStockUseCase.reserve` trả `ReservationView` và lưu `Reservation` (V6) cùng transaction; `CommitReservationUseCase` trừ `on_hand` + `reserved` bằng UPDATE có điều kiện + `inventory_movement` `COMMIT`. `OrderPersistenceAdapter` (dòng đơn ghi một lần, lịch sử chỉ thêm), `OrderNumberSequenceAdapter` (`nextval` + năm từ `Clock`), `ClearCartUseCase`. Không có hạ tầng publish domain event nên D-6 làm bằng lời gọi trực tiếp `ClearCartUseCase` trong cùng transaction (COD); đơn thẻ xóa giỏ khi `PAID` cần biết `cart_id` của đơn → ORD-05/06 thêm cột. `DomainException.details()` đưa `shortages`/`skuIds` vào problem+json. Request kiểm email/số điện thoại bằng chính `Email`/`ShippingAddress` (`@AssertTrue`) để sai định dạng là 400, không 500. `PlaceOrderService` cuối cùng do AI viết theo yêu cầu của chủ dự án (lệch §7), có chú thích từng bước trong code; thứ tự: quote → ảnh chụp dòng/tiền → `Order.place` → giữ hàng → lưu đơn → COD thì commit + xóa giỏ. `CheckoutConcurrencyIT`: 20 người, 5 đôi → đúng 5 đơn, `on_hand = reserved = 0`, 5 `RESERVE` + 5 `COMMIT`.

### TD-08 — Optimistic lock → 409 (1 SP) ✅

- `GlobalExceptionHandler` đổi `ObjectOptimisticLockingFailureException` thành 409 `CONCURRENT_MODIFICATION` (problem+json). Áp cho cả `cart` và `orders`.
- Acceptance: IT hai transaction cùng sửa một giỏ → một bên 409.
- *Làm*: bắt `OptimisticLockingFailureException` (cha của `ObjectOptimisticLockingFailureException`), message không lộ tên entity/id. Acceptance tách hai nửa vì hai request HTTP chạy đua không tất định: `CartPersistenceAdapterIT` dựng hai transaction chồng nhau (tab chậm đọc trước, tab nhanh commit trước) → tab chậm nhận lỗi optimistic lock, thay đổi của tab nhanh được giữ; `GlobalExceptionHandlerTest` kiểm lỗi đó thành 409. Lưu ý: adapter đọc lại entity ở mỗi lần lưu nên chỉ phát hiện xung đột **trong lúc hai transaction chồng nhau**; hai request nối tiếp vẫn là "ghi sau thắng" (đúng ý cho giỏ).

**Demo cuối sprint**: Swagger UI — thêm giỏ → quote → đặt COD → xem tồn kho giảm; chạy IT tranh chấp.

---

## 5. Sprint 11 — "Đặt an toàn, trả bằng thẻ"

**Sprint goal**: gửi lại request không tạo đơn trùng; chọn thẻ thì nhận `clientSecret`; khách đi được 3 bước đầu checkout trên web với COD.

### ORD-04 — `Idempotency-Key` (5 SP) ✅

- Chốt D-3. Filter theo thuật toán [06 §4.3](../06-api-design.md#43-checkout--orders): khóa chỗ bằng `INSERT … ON CONFLICT DO NOTHING`, hash body (SHA-256), lưu response; thiếu header → 400 `IDEMPOTENCY_KEY_REQUIRED`; khác body → 422 `IDEMPOTENCY_KEY_REUSED`; đang xử lý → 409 `REQUEST_IN_PROGRESS`. Lỗi nghiệp vụ 4xx cũng được lưu (gửi lại nhận cùng lỗi); lỗi 5xx thì xóa khóa để retry được.
- Acceptance: `IdempotencyFilterIT` đủ 5 nhánh; IT hai request song song cùng key → một đơn, một 409.
- **Phần cốt lõi**: chủ dự án tự viết luồng trạng thái của khóa.
- *Làm*: AI viết theo yêu cầu của chủ dự án (như ORD-03), giải thích trong PR. `common/web/idempotency`: `IdempotencyFilter` (servlet filter, đọc body để băm SHA-256 rồi trả lại cho controller; bắt response bằng `ContentCachingResponseWrapper`), `IdempotencyStore` (JDBC, mỗi câu tự commit). Đăng ký **theo URL** ở `IdempotencyConfiguration` thay vì annotation như D-3 — filter chạy trước khi biết handler nào, đăng ký URL đơn giản hơn. Lỗi của filter đi qua `HandlerExceptionResolver` nên vẫn là problem+json của `GlobalExceptionHandler`; thêm nhánh `UnprocessableException` (422). `response_body` là `text` (trả lại nguyên văn) thay vì `jsonb`. Lưu cả `Location`. Key không phải UUID cũng là 400 `IDEMPOTENCY_KEY_REQUIRED`. Hai request song song cùng key: kiểm ở mức giành khóa (`IdempotencyIT`: 20 luồng → đúng 1 thắng) vì MockMvc không chạy song song tin cậy; nhánh "đang xử lý → 409" kiểm bằng khóa `IN_PROGRESS` dựng sẵn. Hạn chế: server chết giữa chừng thì key kẹt `IN_PROGRESS` tới 24 h (client nhận 409, dùng key mới); `Set-Cookie` không được trả lại khi replay — lưu ý cho cookie `order_access` ở ORD-05. WEB-10: sinh key mới sau 4xx.

### ORD-05 — Thanh toán thẻ: Stripe PaymentIntent (5 SP) ✅

- Chốt D-4, D-10. `PaymentGatewayPort.createPaymentIntent(orderId, amount)` → adapter `stripe-java` (metadata `orderNumber`, idempotency key Stripe = id đơn) và `FakePaymentGateway`.
- `paymentMethod: CARD` → đơn `PENDING_PAYMENT`, response có `clientSecret`, `reservationExpiresAt`. Bảng `ordering.payment` (provider, `provider_ref`, trạng thái) trong `V7`.
- Cookie `order_access` + `GET /checkout/orders/{orderNumber}` (D-10).
- Acceptance: test adapter Stripe bằng WireMock (không gọi mạng ở CI); IT luồng CARD với adapter giả.
- *Làm*: `stripe-java` 34.2 (API mới: `allowedPaymentMethodTypes = [card]` thay cho `payment_method_types`), `StripeClient` có timeout 3 s / 10 s và 2 lần thử lại cùng idempotency key; `PaymentConfiguration` chọn `StripePaymentGateway` khi có `STRIPE_SECRET_KEY`, không thì `FakePaymentGateway` (`provider: FAKE`) — chọn theo key thay vì theo profile. Gọi Stripe là **bước cuối trong transaction** đặt đơn: hết hàng thì không tạo PaymentIntent thừa, Stripe lỗi thì rollback cả đơn (500, `Idempotency-Key` được nhả); đổi lại khóa dòng tồn kho giữ thêm một lần gọi Stripe, và PaymentIntent có thể mồ côi nếu DB commit lỗi sau khi Stripe đã tạo (không ai có `clientSecret` nên không thu tiền). Stripe lỗi trả 500 chung, chưa có mã riêng. Bảng `ordering.payment` ở **`V8`** (V7 đã dùng cho ORD-04), có domain `Payment` (`start` → `PENDING`; ORD-06 thêm chuyển trạng thái); `client_secret` không lưu. Cookie `order_access`: token 32 byte base64url, `orders.access_token_hash` là SHA-256, hạn tính từ `placed_at` + 1 giờ (`Order.GUEST_ACCESS_WINDOW`, không thêm cột), so sánh thời gian hằng định; mọi trường hợp không xem được đều là 404 `ORDER_NOT_FOUND`. `Location` của đơn mới đổi sang `/api/v1/checkout/orders/{n}` vì `/orders/{n}` (member) chưa có. Sửa hạn chế của ORD-04: `common.idempotency_key.response_set_cookie` lưu và phát lại `Set-Cookie`. Key local: `backend/.env.example` (để trống) → chép thành `backend/.env` (gitignore); chỉ profile `local` đọc qua `spring.config.import: optional:file:.env[.properties]`, biến môi trường thật vẫn thắng. Chưa làm: cột `cart_id` để xóa giỏ khi `PAID` (để ORD-06, nơi cần nó); `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY` cho WEB-10. **Sau đó REV-01 sửa** phần gọi Stripe trong transaction và mã lỗi 500 (xem REV-01).

### WEB-10 — Checkout bước 1–3 + COD (5 SP) ✅

- Chốt D-11. `features/ordering`: `api/ordering.client.ts`, form email + địa chỉ (React Hook Form + Zod, lỗi tiếng Việt từ `shared/i18n`), chọn giao hàng (giá từ `/checkout/quote`), chọn COD/thẻ; tóm tắt đơn bên phải.
- Nút "Thanh toán" ở `/cart` (retro M2). Tạo `Idempotency-Key` (UUID) một lần mỗi lượt checkout, giữ trong `sessionStorage` để retry dùng lại.
- COD → gọi đặt hàng → chuyển sang trang xác nhận (bản tối giản, hoàn thiện ở WEB-11). 409 `INSUFFICIENT_STOCK` → quay về giỏ, đánh dấu dòng thiếu.
- Acceptance: component test validate form; test hook đặt hàng giữ cùng key khi retry; thử tay COD trên Edge.
- *Làm*: thêm `react-hook-form`, `zod`, `@hookform/resolvers`; `shared/ui` có `input`, `label`, `radio-group` (shadcn, viết tay theo bản shadcn). `Idempotency-Key` **gắn với body** thay vì "một key mỗi lượt checkout": cùng body → cùng key, body đổi → key mới (tránh 422 khi khách sửa địa chỉ sau lỗi mạng); 2xx hoặc 4xx (server đã lưu) → bỏ key, lỗi mạng/5xx/`REQUEST_IN_PROGRESS` → giữ. Mutation đặt đơn dùng `networkMode: 'always'`: mặc định TanStack tạm dừng mutation khi trình duyệt offline, nút treo "Đang đặt hàng…" mà không báo gì (chủ dự án phát hiện khi thử tay). Dòng thiếu hàng do `cart` lưu (`rememberShortLines`, `sessionStorage`), khóa nút "Thanh toán" tới khi sửa dòng. Thẻ hiện "Sắp có" (bước 4 Stripe Elements ở WEB-11). Trang xác nhận tối giản đọc `GET /checkout/orders/{n}` bằng cookie `order_access`. Sửa kèm backend: schema OpenAPI `Address` của ORD-05 bị đè (record lồng trùng tên) → đổi tên `ShippingAddressResponse`/`OrderLineResponse`/`PaymentResponse`. Thử tay: trình duyệt tự động không kết nối được nên chạy đầu-cuối bằng HTTP qua proxy Next (`:3000/api/v1`): thêm giỏ → quote → đặt COD hai lần cùng key → một đơn, lần hai `Idempotent-Replayed` + cookie; xem đơn có cookie 200, không cookie 404; giỏ về 0; các trang `/checkout`, xác nhận, `/cart` 200. **Chưa thử bằng tay trên Edge** — chủ dự án thử lại trước khi merge.

**Demo cuối sprint**: đặt đơn COD trên web; bấm "Đặt hàng" hai lần (hoặc giả mạng chập chờn) vẫn một đơn.


### REV-01 — Sửa sau deep review (3 SP) ✅

Ngoài kế hoạch ban đầu; chủ dự án yêu cầu sửa hết, đối chiếu bộ bài [docs/16](../16-lesson-map.md).

- **Stripe ra khỏi transaction** ([G4.06](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md)): `PlaceOrderService` chỉ ghi DB; `StartCardPaymentService` (không `@Transactional`) sau `POST /checkout/orders/{n}/payment` (cookie `order_access`) tạo PaymentIntent lần đầu, đọc lại (`retrievePaymentIntent`) các lần sau; request song song gặp `uk_payment_order` thì bỏ qua (cùng PaymentIntent vì idempotency key = id đơn). `clientSecret` không còn nằm trong `common.idempotency_key.response_body`. `GuestOrderAccess` dùng chung cho xem đơn và thanh toán.
- Lỗi cổng thanh toán → 503 `PAYMENT_PROVIDER_UNAVAILABLE` (nhánh mới `ServiceUnavailableException` trong `common`, như `ErrorCategory.UNAVAILABLE` của A1A) thay cho 500; đơn COD/không còn chờ → 409 `ORDER_NOT_PAYABLE`.
- Một tiền tệ (BD-05) có CHECK ở DB: `V9__single_currency.sql`. Tên thật của thương hiệu ra khỏi code/seed/test: `V10__neutral_catalog_names.sql` (`ORIGINALS` → `HERITAGE`, tên màu seed), mã mẫu `TC3189`.
- Năm trong mã đơn theo giờ Việt Nam (`strideshop.ordering.business-zone`); giới hạn 999.999 đơn ghi TD-11.
- Gom phần lặp: `SkuSummaryView.effectivePrice()`, `common/web/CookieValues` (`cart_id`, `strideshop.web.cookie-secure` thay `strideshop.cart.cookie-secure`).
- ArchUnit thêm: module không phụ thuộc vòng; `common` không phụ thuộc module nghiệp vụ.
- Frontend: `idempotency-key.ts` lưu dấu vân tay (cyrb53) của body thay vì body có email, địa chỉ.

### CART-04 — Chặn thêm SKU hết hàng vào giỏ (1 SP) ✅

- FR-CAT-05 phần API: `AddCartItemService` hỏi `GetAvailabilityUseCase`; `OUT` → 409 `OUT_OF_STOCK` (`SkuOutOfStockException`), giỏ giữ nguyên. Frontend hiện câu riêng cho mã này. PDP đã khóa "Add to Bag" khi hết size từ WEB-05.

---

## 6. Sprint 12 — "Thanh toán xong vòng"

**Sprint goal**: trả bằng thẻ test tới `PAID`, đơn không trả thì hết hạn và nhả hàng; phát hành `v0.4.0`.

### ORD-06 — Webhook Stripe (5 SP, gồm TD-07)

- `POST /webhooks/stripe`: xác thực `Stripe-Signature` (sai → 400, không đụng DB); dedupe bằng bảng `ordering.processed_webhook_event` (`event_id` PK, `INSERT … ON CONFLICT DO NOTHING`) trong cùng transaction với đổi trạng thái (FR-CHK-08).
- `payment_intent.succeeded` → `Order.markPaid` → commit reservation (`inventory`) → `OrderNotificationPort` (log, D-8). `payment_intent.payment_failed` → ghi nhận, đơn vẫn `PENDING_PAYMENT` để khách thử lại tới khi hết hạn.
- TD-07 theo D-7: đơn `EXPIRED`/`CANCELLED` mà tiền về → refund + cờ, không đổi trạng thái. Viết ADR-0010 "Thanh toán tới muộn".
- Theo DISC-02: refund đổi `Payment` sang `REFUNDED` (migration đổi CHECK trạng thái thành `PENDING | SUCCEEDED | CANCELED | REFUNDED`, BD-11); `payment_intent.payment_failed` chỉ ghi log (BD-14); email xác nhận đơn COD lúc đặt và đơn thẻ lúc `PAID` đi qua event sau commit (BD-13); thêm cột `orders.cart_id` (dùng cho xóa giỏ và BD-09).
- Acceptance: IT tự ký payload: hợp lệ → `PAID` + `on_hand` giảm; gửi lại cùng event → không đổi gì; chữ ký sai → 400; tiền về sau `EXPIRED` → refund được gọi.
- **Phần cốt lõi**: dedupe + thứ tự commit do chủ dự án tự viết.
- Thêm (chủ dự án chốt, TD-10): phát domain event trong cùng app sau khi lưu đơn; listener ở `ordering/infrastructure/event` (không ở `cart`, tránh phụ thuộc vòng — TD-10) nghe `OrderPaidEvent` để xóa giỏ (cần cột `cart_id` của đơn) và `OrderPlacedEvent` cho COD, gọi `ClearCartUseCase` — **chuyển nhánh COD của ORD-03 sang event**, bỏ lời gọi `ClearCartUseCase` trong `PlaceOrderService`. Listener chạy sau commit: xóa giỏ lỗi không làm hỏng đơn. Giữ hàng, trừ kho vẫn gọi trực tiếp (phải cùng transaction).
- **Kết quả** ✅: `StripeWebhookController` + `StripeWebhookVerifier` (chữ ký, tolerance 5 phút) → `HandlePaymentEventService` (không transaction) → `CardPaymentRecorder.confirm` (một transaction: tìm payment/đơn → nhánh tiền về muộn không ghi gì → dedupe → `markSucceeded` + `markPaid` + commit kho → lưu → phát event). Tiền về muộn: hoàn qua cổng ngoài transaction rồi `recordRefund`. `V11__stripe_webhook.sql`. ADR-0010 đã có từ DISC-02, không viết lại. `OrderEventsListener` (`AFTER_COMMIT` + `REQUIRES_NEW`) xóa giỏ + gửi xác nhận cho COD lúc đặt và thẻ lúc trả; `PlaceOrderService` bỏ `ClearCartUseCase`. Test: `StripeWebhookIT` (8 ca, gồm 6 lần gửi đồng thời → trừ kho một lần), `CardPaymentRecorderTest`, `StripeWebhookVerifierTest`.

### ORD-07 — Job hết hạn reservation + đơn thay thế (5 SP)

- `@Scheduled` mỗi phút + **ShedLock** (JDBC, bảng `common.shedlock`): lấy reservation `ACTIVE` quá hạn bằng `FOR UPDATE SKIP LOCKED` theo lô, hủy PaymentIntent (D-7) → `release` → `Order.expire`.
- BD-10: job nằm ở `ordering` (hỏi cổng thanh toán trước khi nhả). PaymentIntent đã `succeeded` → xử lý như webhook thành công; `processing` hoặc hủy lỗi → bỏ qua, lần sau thử lại; hủy được → `Payment` `CANCELED`, nhả hàng, `EXPIRED`.
- BD-09 (+2 SP, DISC-02): `PlaceOrderService` gặp đơn `PENDING_PAYMENT` cùng `cart_id` → hủy PaymentIntent của đơn cũ (ngoài transaction, trước), rồi trong transaction: hủy đơn cũ `SUPERSEDED` + nhả hàng → giữ hàng cho đơn mới. Stripe báo đơn cũ đã trả → đơn cũ `PAID`, đơn mới 409 `PREVIOUS_ORDER_PAID`. Đơn mới thiếu hàng thì transaction rollback, đơn cũ còn `PENDING_PAYMENT` với PaymentIntent đã hủy và job dọn sau (không mất tiền, không giữ hàng sai). Dùng chung bước "hủy PaymentIntent rồi nhả" với job.
- Acceptance thêm: Clock giả + cổng giả báo `succeeded` → đơn `PAID`, không `EXPIRED`; báo `processing` → đơn giữ nguyên; đặt lại từ cùng giỏ → đơn cũ `CANCELLED` (`SUPERSEDED`), `reserved` chỉ tính đơn mới.
- Cùng job dọn `idempotency_key` quá 24 h (D-3).
- Acceptance: IT dùng `Clock` giả đẩy thời gian 16 phút → đơn `EXPIRED`, `reserved` về đúng; hai lần chạy song song không nhả hai lần.
- **Kết quả** ✅: `ReservationExpiryJob` (`ordering/infrastructure/scheduler`, `fixedDelay` 1 phút, ShedLock `reservation-expiry`) → `ExpireOverdueOrdersService` (không transaction): lấy lô 50 đơn có reservation `ACTIVE` quá hạn qua `inventory` (`FindOverdueHoldsUseCase`), từng đơn: `PendingPaymentResolver` hỏi cổng (`retrievePaymentStatus`, rồi `cancelPaymentIntent` nếu còn chờ trả; hủy được → `Payment` `CANCELED` ghi ngay; đã `succeeded` → `CardPaymentRecorder.confirm` với event id `poll:<pi>` như webhook; `processing`/cổng lỗi → để lần sau) → `PendingOrderCloser.expire` (một transaction: `ReleaseReservationUseCase` + `Order.expire`). Một đơn lỗi không chặn cả lô. BD-09: `PlaceOrderService` thành bộ điều phối không transaction (tìm đơn chờ cùng giỏ qua `uk_orders_pending_cart`, resolver từng đơn: `PAID` → 409 `PREVIOUS_ORDER_PAID`, chưa biết → 503 `PAYMENT_PROVIDER_UNAVAILABLE`), phần transaction cũ chuyển sang `OrderPlacer` và gọi `PendingOrderCloser.supersede` (đơn cũ `CANCELLED`, ghi chú `superseded by a new order`) trước khi giữ hàng. `common/job`: `SchedulingConfig` (ShedLock luôn bật, hẹn giờ tắt bằng `strideshop.scheduling.enabled=false` ở profile test), `IdempotencyKeyCleanupJob` (mỗi giờ, xóa key > 24 h — job riêng chứ không chung lượt chạy mỗi phút; không thêm index `created_at`, đo ở [perf/idempotency-cleanup.md](../perf/idempotency-cleanup.md)). `V12__reservation_expiry.sql`: `common.shedlock`, `inventory.reservation.expiry_check_after`; `V13__one_pending_order_per_cart.sql`: `uk_orders_pending_cart` (đo ở [perf/superseded-order-lookup.md](../perf/superseded-order-lookup.md); `status` viết thẳng trong `@Query` vì generic plan với tham số không dùng được index một phần). Test: `ReservationExpiryIT` (13 ca: hết hạn, chưa tới hạn, chưa mở bước trả, đã trả mà mất webhook, `processing`, 6 lần chạy song song → nhả đúng một lần, khóa ShedLock, đặt lại COD/thẻ, đơn cũ đã trả → 409, `processing` → 503, đơn mới thiếu hàng → rollback rồi job dọn, dọn idempotency key), `PendingPaymentResolverTest`, `PendingOrderCloserTest`, `ExpireOverdueOrdersServiceTest`, `PlaceOrderServiceTest`, `OrderPlacerTest`, `ReleaseReservationServiceTest`, `FindOverdueHoldsServiceTest`, `StripePaymentGatewayTest` (WireMock: map trạng thái, hủy, hủy bị từ chối), `FakePaymentGatewayTest`, `PaymentTest`.
- **Khác kế hoạch**: (1) Không `FOR UPDATE SKIP LOCKED`: job gọi Stripe cho từng đơn, giữ khóa dòng qua cả lô là đúng cái G4.06 cấm. Hai lần chạy chồng nhau bị chặn ba lớp: ShedLock (một instance một lượt), `Reservation.requireActive` (nhả lần hai → `RESERVATION_NOT_ACTIVE`), `@Version` của reservation/đơn/payment (hai transaction cùng đọc `ACTIVE` → lần lưu sau lỗi optimistic lock, rollback cả câu UPDATE tồn kho). IT 6 luồng song song xác nhận. (2) `Payment` `CANCELED` ghi ngay khi Stripe xác nhận hủy (transaction ngắn riêng), không đợi transaction đóng đơn; closer chỉ đóng đơn chưa có payment hoặc payment đã `CANCELED`. Gặp payment `PENDING` nghĩa là khách vừa mở bước trả tiền sau lần hỏi cổng: để lần sau (job) hoặc 503 (đặt lại). (3) Đặt lại khi đơn cũ đang `processing` → 503, không chờ. (4) `ReleaseReservationService` tự sắp dòng theo SKU như `StockReserver` (chống deadlock), không dựa vào thứ tự đọc từ DB. Hạn chế còn lại: PaymentIntent tạo *sau* khi đơn đã đóng (khách bấm trả tiền đúng lúc job chạy) không bị hủy ở Stripe; khách trả thì đi lưới an toàn BD-11 (hoàn tự động).

### ARCH-01 — Bounded context + module `payment` (8 SP) ✅

- Ghi bản đồ bounded context vào [docs/03 §1](../03-domain-model.md#1-subdomain-bounded-context-context-map) và [docs/04 §4](../04-architecture.md), [ADR-0011](../adr/0011-bounded-contexts.md): không có module `admin` (vai trò, không phải nghiệp vụ; API staff ở module sở hữu), wishlist thuộc Shopping (`cart`), Customer khác Identity, Fulfillment để sau (TD-13).
- Tách `payment` khỏi `ordering` ([ADR-0012](../adr/0012-payment-module.md)): mỗi đơn trực tuyến một `Payment` (`AWAITING`/`PAID`/`CLOSED`/`REFUNDED`) tạo cùng transaction đặt đơn, nhiều `PaymentAttempt` (`OPEN`/`SUCCEEDED`/`CANCELED`/`REFUNDED`); BD-16 sửa theo mô hình này. Port cổng trung lập `PaymentProviderPort`, trong `application` không còn chữ Stripe.
- `ordering` gọi `payment` qua use case: `OpenPaymentUseCase` (trong transaction đặt đơn), `StartPaymentAttemptUseCase`, `SettlePaymentUseCase` (không transaction, gọi cổng), `ClosePaymentUseCase` (`MANDATORY`, cùng transaction đóng đơn). `payment` báo lại bằng `PaymentSucceededEvent`, `ordering` nghe **đồng bộ** (`PaymentEventsListener` → `MarkOrderPaidUseCase`, `MANDATORY`).
- `V14__payment_module.sql`: schema `payment`, chuyển dữ liệu `ordering.payment` cũ, dời bảng dedupe thành `payment.processed_provider_event`. Đo index ở [perf/payment-lookup.md](../perf/payment-lookup.md).
- **Kết quả** ✅: API không đổi (OpenAPI giữ nguyên); hai mã lỗi mới: 409 `PAYMENT_CLOSED` (đơn vừa đóng trong lúc tạo lần thử: lần thử bị hủy ở cổng), 503 `PREVIOUS_ORDER_PAYMENT_PENDING` (thay `PAYMENT_PROVIDER_UNAVAILABLE` khi đặt lại mà chưa chắc đơn cũ còn nhận tiền). Test: `PaymentTest` (domain), `OpenPaymentServiceTest`, `StartPaymentAttemptServiceTest`, `SettlePaymentServiceTest`, `ClosePaymentServiceTest`, `PaymentRecorderTest`, `HandleProviderEventServiceTest`, `LatePaymentRefunderTest`, `PaymentProvidersTest`, `MarkOrderPaidServiceTest`, `StartCardPaymentServiceTest`, `PaymentEventsListenerTest`, `PaymentSchemaIT`, `PaymentPersistenceAdapterIT`; `StripeWebhookIT`, `ReservationExpiryIT`, `PlaceOrderIT`, `IdempotencyIT`, `CheckoutConcurrencyIT` kiểm thêm bảng `payment.*`. PIT 96%.
- **Khác ORD-07**: (1) Hạn chế còn lại của ORD-07 (PaymentIntent tạo sau khi đơn đã đóng không bị hủy) đã hết: lần thử luôn được ghi kể cả khi thanh toán đã đóng, rồi hủy ngay ở cổng và trả 409 `PAYMENT_CLOSED`; khách vẫn kịp trả thì lưới an toàn BD-11 hoàn. (2) Job hoặc đặt lại mà thấy cổng báo đã thu thì không còn ghi một dòng dedupe giả `poll:<pi>`: lần hỏi cổng không phải sự kiện của cổng, webhook tới sau là lần nhận đầu và gặp thanh toán đã `PAID` nên không làm gì. (3) Tiền về cho lần thử thứ hai khi đã có lần thử khác trả: chỉ lần thử đó được hoàn, thanh toán vẫn `PAID` (BD-16).

### REV-02 — Sửa sau deep review ORD-07 + ARCH-01 (3 SP) ✅

Deep review trước khi merge ORD-07 và ARCH-01. Chi tiết từng case (kịch bản, vì sao test không bắt, bài học, test chặn) ở [reviews/2026-12-12-ord07-arch01.md](../reviews/2026-12-12-ord07-arch01.md).

| # | Lỗi | Sửa |
|---|---|---|
| 1 | Hai tab cùng giỏ → hai đơn chờ (BD-09 không giữ khi đồng thời) | `uk_orders_pending_cart` UNIQUE, `saveAndFlush`, 409 `CHECKOUT_IN_PROGRESS` |
| 2 | Thay đơn (nhả rồi giữ) có thể deadlock | `LockStockUseCase`: khóa trước hợp SKU cũ ∪ mới theo thứ tự |
| 3 | `CommitReservationService` trừ kho theo thứ tự đọc từ DB | Sắp theo SKU (lỗi từ ORD-03) |
| 4 | Lô job bị lấp mãi bởi đơn chưa ngã ngũ | `reservation.expiry_check_after`, hoãn 5 phút |
| 5 | Webhook commit giữa lúc đóng đơn → 500 | `ClosePaymentUseCase` trả `PaymentClosing` |
| 6 | Đổi cổng → `settle` ném lỗi, đơn không bao giờ hết hạn | Lệch cổng → `UNDECIDED` + log error |
| 7 | Vị trí lần thử từ snapshot cũ → `clientSecret` của PaymentIntent đã hủy | `Recorded(accepting, attemptOpen)`, tạo lại ở vị trí mới |
| 8 | Job đếm `failed` cho cuộc đua bình thường | Đơn vừa kết thúc → bỏ qua; chỉ lượt giữ còn `ACTIVE` mới là lỗi |
| 9 | Quy ước exception trong CLAUDE.md, docs/14 còn ba nhánh | Năm nhánh như `common.domain.error` |

### WEB-11 — Stripe Elements + trang xác nhận (3 SP) ✅

- Đặt đơn thẻ xong gọi `POST /checkout/orders/{n}/payment` (REV-01) lấy `clientSecret`, 503 thì cho thử lại; `@stripe/react-stripe-js` Payment Element với `clientSecret`; `return_url` → `/checkout/confirmation/[orderNumber]`; trang xác nhận đọc `GET /checkout/orders/{orderNumber}` (cookie D-10), hiện trạng thái (đang chờ webhook thì tự làm mới vài lần), dòng hàng, tổng, địa chỉ.
- Không có publishable key → bước thẻ báo "chưa cấu hình", COD vẫn chạy.
- Acceptance: thử tay thẻ `4242 4242 4242 4242` và thẻ bị từ chối `4000 0000 0000 0002` với `stripe listen`; ghi kết quả vào PR.
- *Làm*: bước 4 là **trang riêng** `/checkout/payment/[orderNumber]` thay vì `?step=4` trong `/checkout` (D-11): sau khi đặt, đơn nằm trên server, còn state form thì mất khi tải lại trang, mà khách cần quay lại trả tiếp được (từ trang xác nhận, sau 3-D Secure thất bại). Lấy `clientSecret` bằng query (POST gọi lại an toàn từ REV-01, `staleTime: Infinity`, không gọi lại khi đổi tab vì Payment Element không đổi được `clientSecret`); `ORDER_NOT_PAYABLE`/`PAYMENT_CLOSED`/đơn đã hết chờ → trang xác nhận; `ORDER_NOT_FOUND` → mời đặt lại từ giỏ. `confirmPayment` với `redirect: 'if_required'` (thẻ không 3DS không rời trang); `payment_intent_unexpected_state` (PaymentIntent đã bị job hủy) → trang xác nhận; lỗi thẻ/nhập liệu hiện câu tiếng Việt của Stripe, lỗi khác câu chung. Backend dùng cổng `FAKE` (thiếu `STRIPE_SECRET_KEY`) mà frontend có publishable key → cũng báo "chưa cấu hình" thay vì mở Stripe với secret giả. Xác nhận hỏi lại mỗi 2 giây trong 30 giây (tính từ lúc mở trang); `PAID` → làm mới giỏ. Kèm thông báo cho 3 mã lỗi đặt lại từ giỏ của ORD-07/ARCH-01. Test: `card-payment.test.tsx` (12), `order-confirmation.test.tsx` (6), `payment-step.test.tsx` (2), `use-place-order.test.tsx` (+2); Stripe giả ở ranh giới `@stripe/react-stripe-js`. Chạy đầu-cuối 2026-12-13 trên Edge (Playwright điều khiển, không phải bấm tay) với Stripe test mode + `stripe listen`: `4242…` → webhook 200, đơn `PAID`, `on_hand` −1, giỏ về 0; `4000…0002` → báo "Thẻ của quý vị đã bị từ chối.", đơn vẫn chờ, tải lại trang rồi trả bằng `4242…` trên cùng lần thử → `PAID`; COD → `CONFIRMED_COD`, `on_hand` −1; 4 đơn thẻ bỏ dở → sau 15 phút `EXPIRED`, PaymentIntent hủy, `reserved` về 0. Thẻ cần 3-D Secure `4000 0025 0000 3155` (cùng cách chạy, thử lúc làm REV-03): xác thực thành công → `PAID`; xác thực thất bại → báo lỗi, đơn vẫn chờ, trả lại bằng chính thẻ đó → `PAID`.

### REV-03 — Sửa sau khi đo tải đặt đơn (3 SP) ✅

Đo tải để chuẩn bị REL-04 làm treo backend. Chi tiết từng case ở [reviews/2026-12-13-checkout-load.md](../reviews/2026-12-13-checkout-load.md).

| # | Lỗi | Sửa |
|---|---|---|
| 1 | Số đơn cùng lúc ≥ cỡ connection pool → cả pool chờ nhau 30 giây, hàng loạt 500, giỏ không xóa | `OrderEventsListener` chạy `@Async` |
| 2 | Sửa giỏ rồi đặt lại sau lỗi mạng → nhận kết quả của giỏ cũ | Key gắn với `cartRevision` ở frontend |
| 3 | Đơn đã commit, lưu `Idempotency-Key` lỗi → khách nhận 500 | Ghi log, vẫn trả 201; phần còn lại là TD-14 |
| 4 | Connection pool dùng mặc định, chờ tới 30 giây | Khai báo `maximum-pool-size`, `connection-timeout` 5 giây |
| 5 | Bấm "Thêm vào giỏ" liên tục → số mini-cart sai | Hoàn tác đúng phần đã cộng, đọc lại giỏ khi lượt cuối xong |

### CART-03 — Cảnh báo ở giỏ: hết hàng, đổi giá (3 SP) → dời M4 (DISC-02)

- FR-CART-05: `GET /cart` kèm `availability` từng dòng (`GetAvailabilityUseCase`), dòng thiếu hàng bị đánh dấu và nút "Thanh toán" khóa tới khi sửa. (Toast `OUT_OF_STOCK` khi Add to Bag đã làm ở CART-04.)
- Trễ thì dời sang đầu M4: checkout đã chặn thiếu hàng ở ORD-03 nên không ảnh hưởng tiêu chí M3.

### REL-04 — Phát hành `v0.4.0` (1 SP) ✅

- Ma trận truy vết, CHANGELOG, đo `POST /checkout/orders` sơ bộ (p95 local, ghi `docs/perf/checkout.md` làm mốc cho NFR-PERF-02; k6 thật ở M5), tag + GitHub Release, retro M3 (§8), cập nhật README và [13](../13-roadmap-backlog.md).

**Demo cuối sprint**: luồng đầy đủ ở exit criteria, gồm cả đơn để hết hạn.

---

## 7. Rủi ro và điều chỉnh phạm vi

| Rủi ro | Xử lý |
|---|---|
| ORD-03 (8 SP) là phần khó nhất, có thể tràn Sprint 10 | Làm ngay đầu sprint; TD-08 là phần cắt được của Sprint 10. Trượt > 30% thì dời WEB-10 sang nửa đầu Sprint 12, WEB-11 làm gọn (chỉ trang xác nhận) |
| Phụ thuộc Stripe (tài khoản, mạng, đổi API) | Mọi gọi Stripe sau `PaymentGatewayPort`; CI chỉ dùng adapter giả + WireMock + payload tự ký. Ghim phiên bản `stripe-java` và API version |
| Lộ secret | Key chỉ ở env; `.env.example` để trống; bật GitHub secret scanning push protection nếu chưa |
| Transaction dài giữ khóa `stock_item` khi gọi Stripe | ORD-05 lúc đầu làm ngược (gọi trong transaction); REV-01 sửa: đặt đơn chỉ ghi DB, `POST /checkout/orders/{n}/payment` gọi Stripe sau khi đơn đã commit; lỗi → 503, đơn vẫn `PENDING_PAYMENT`, khách gọi lại, không trả thì job dọn. BD-09 (ORD-07) cũng hủy PaymentIntent cũ ngoài transaction |
| Job hết hạn chạy trùng khi scale (M5 chạy 2 instance) | ShedLock ngay từ M3. Không dùng `SKIP LOCKED` vì sẽ giữ khóa trong lúc gọi Stripe; hai lần chạy chồng nhau vẫn an toàn nhờ `requireActive` và `@Version` |
| Webhook tới trước khi đơn kịp commit | Không tìm thấy đơn → trả 500 để Stripe gửi lại (Stripe retry tới 3 ngày); không ghi `processed_provider_event` trong trường hợp này |
| AI viết hộ phần cốt lõi ([13 §6](../13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát)) | M2 để AI viết cả `filters.ts` và optimistic cart, lệch quy tắc. M3 **chủ dự án tự viết**: điều phối `PlaceOrderService`, luồng khóa idempotency, dedupe + commit ở webhook. AI viết migration, adapter, controller, UI form, test boilerplate và giải thích |
| Lệch khuôn | Backend đối chiếu A1A-T-Pro như M1–M2; frontend theo [ADR-0009](../adr/0009-frontend-structure.md) |

## 8. Retro M3

> **Bản nháp** — Claude soạn từ số liệu; phần cảm nhận cần chủ dự án tự viết lại.

### 8.1. Số liệu

| | Kế hoạch | Thực tế |
|---|---|---|
| Story | 43 SP | 61 SP: xong hết kế hoạch, thêm ARCH-01 (8), REV-01 (3), CART-04 (1), REV-02 (3), REV-03 (3). 10 SP là sửa lỗi sau khi đã "xong" |
| Test backend | giữ ngưỡng | 734 unit + 200 IT (M2: 459 + 101), JaCoCo ≥ 80%, PIT 96% |
| Test frontend | — | 122 test Vitest (M2: 55) |
| Đặt đơn ở 20 RPS | ghi mốc | p95 59 ms ở máy dev ([perf/checkout.md](../perf/checkout.md)) |
| Lỗi tìm ra khi review và đo tải | — | REV-01 (3 nhóm), REV-02 (9 + 4), REV-03 (5), ghi ở [reviews/](../reviews/README.md) |

### 8.2. Làm tốt

- Đúng dữ liệu dựa vào DB, không dựa vào `if`: `UPDATE` có điều kiện, khóa chính chống trùng, index UNIQUE, `version`. Không lượt đo nào bán quá tồn, kể cả lúc backend treo.
- Viết test đỏ trước khi sửa, rồi mới sửa: lỗi treo pool và lỗi số mini-cart đều tái hiện được bằng test.
- Chốt nghiệp vụ (DISC-02) trước webhook: "chỉ hết hạn khi tiền không thể về nữa" làm luồng trễ hạn đơn giản hẳn.
- Tách module `payment` trước khi làm màn hình nhập thẻ, lúc còn ít code phụ thuộc.
- Chạy đầu-cuối với Stripe test mode: thành công, bị từ chối, 3-D Secure, bỏ dở rồi hết hạn.

### 8.3. Cần cải thiện

- **Ba lần phải sửa lại thứ đã báo xong.** Hai lỗi nặng nhất (gọi Stripe trong transaction, hết kết nối DB) đều lọt qua lúc toàn bộ test đang xanh.
- Test đồng thời chỉ cho 20 người mua 5 đôi nên không bao giờ vượt cỡ pool. Từ M4: luồng ghi nào cũng có test với số lượt **thành công** cùng lúc lớn hơn cỡ pool.
- Đo tải để tới cuối mốc mới làm. Lẽ ra nên chạy ngay sau ORD-03, khi luồng đặt đơn vừa có.
- Chưa có metrics (chỉ health, info): nguyên nhân treo phải suy ra từ log của HikariCP. Cần trước khi triển khai ở M5.
- M3 plan §7 cam kết chủ dự án tự viết phần cốt lõi (điều phối đặt đơn, khóa idempotency, dedupe webhook). *(Chủ dự án bổ sung: thực tế tự viết được phần nào; phần nào đã giải thích lại được sau khi đọc [docs/17](../17-usecase-walkthrough.md).)*

### 8.4. Mang sang M4

- FR-CART-05 cảnh báo ở giỏ, FR-CAT-06 "sắp hết hàng", BD-12 `expectedTotal` + 409 `PRICE_CHANGED`.
- TD-17 (món thêm ngay sau khi đặt có thể mất theo giỏ), TD-18 (hai tab cùng đặt COD thành hai đơn).
- Staff chuyển trạng thái đơn (FR-ORD-07), hủy đơn kèm cộng lại kho và hoàn tiền (FR-ORD-06): domain đã có, chưa có API.
