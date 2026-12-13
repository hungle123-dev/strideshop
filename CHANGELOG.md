# Changelog

Mọi thay đổi đáng chú ý của dự án được ghi ở đây.

Định dạng theo [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), phiên bản theo [Semantic Versioning](https://semver.org/spec/v2.0.0.html). Trước `1.0.0`, API có thể đổi giữa các bản minor.

## [Unreleased]

### Changed

- **Module thanh toán riêng và bản đồ bounded context** (ARCH-01; ADR-0011, ADR-0012): thanh toán tách khỏi `ordering` thành module `payment` (schema `payment`, `V14__payment_module.sql` chuyển dữ liệu cũ rồi bỏ `ordering.payment`; bảng dedupe thành `payment.processed_provider_event`). Mỗi đơn thẻ một thanh toán (`AWAITING` → `PAID` | `CLOSED`, `PAID` → `REFUNDED`) tạo cùng lúc đặt đơn, và nhiều lần thử (`PaymentAttempt`, mỗi lần một PaymentIntent): lần thử bị hủy thì lần bấm trả tiền sau tạo lần thử mới thay vì đọc lại PaymentIntent đã chết. Idempotency key gửi Stripe là `<paymentId>-<vị trí lần thử>` (trước là id đơn). Đơn thành `PAID` trong cùng transaction với thanh toán, qua `PaymentSucceededEvent`. API không đổi; mã lỗi mới: 409 `PAYMENT_CLOSED` (đơn vừa đóng trong lúc tạo lần thử, lần thử bị hủy ngay ở cổng), 503 `PREVIOUS_ORDER_PAYMENT_PENDING` thay `PAYMENT_PROVIDER_UNAVAILABLE` khi đặt lại từ giỏ mà chưa chắc đơn cũ còn nhận tiền. Tiền về cho một lần thử thừa (đã có lần thử khác trả) chỉ hoàn lần thử đó. Docs 03 §1 (subdomain, bounded context, context map), 04, 05, 06, 13 (TD-13 Fulfillment), 14, 15; số đo index ở `docs/perf/payment-lookup.md`.
- Đặt đơn COD không còn xóa giỏ trong transaction đặt đơn: giỏ được xóa ngay sau commit qua `OrderPlacedEvent` (TD-10), lỗi lúc xóa giỏ không làm hỏng đơn.
- **Nghiệp vụ checkout và thanh toán** (DISC-02, đã chốt): luật BD-09..17 ở `docs/02` (mỗi giỏ một đơn chờ, chỉ hết hạn khi tiền không thể về, tiền về muộn thì hoàn tự động, email COD, hoàn tiền toàn bộ, đơn guest, mô hình kho); sửa câu chữ FR-CHK-01/02/04/07, FR-ORD-05/06; thêm FR-ORD-09 (staff hủy đơn đang xử lý / giao thất bại), FR-ORD-10 (trả hàng cả đơn); vòng đời đơn và thanh toán đầy đủ ở `docs/03 §4`; ADR-0010. FR-CART-05 / CART-03 dời sang M4.
- **Bản đồ bài học theo mốc** (`docs/16-lesson-map.md`): mỗi mốc M0–M9 và mỗi story M3 dùng bài nào trong bộ Lessons, áp vào chỗ nào; ghi rõ chỗ code từng ngược bài (ORD-05 gọi Stripe trong transaction, G4.06 — đã sửa ở REV-01). `docs/README` thêm mục 15 và 16.
- **Thanh toán thẻ là bước riêng sau khi đặt đơn** (REV-01, G4.06): `POST /api/v1/checkout/orders` chỉ ghi DB, không gọi Stripe nữa và response **không còn `payment`**. Đơn thẻ gọi tiếp `POST /api/v1/checkout/orders/{orderNumber}/payment` (cookie `order_access`) để nhận `{ provider, clientSecret }`: lần đầu tạo PaymentIntent và lưu `ordering.payment`, các lần sau đọc lại đúng PaymentIntent đó. `clientSecret` không còn bị lưu trong `common.idempotency_key`.
- Dòng sản phẩm `ORIGINALS` đổi thành `HERITAGE`, tên màu và mã mẫu trong seed/test đổi sang tên tự đặt (không dùng tên thương hiệu thật); `V10__neutral_catalog_names.sql` đổi dữ liệu đã có. Bộ lọc `line=originals` thành `line=heritage`.
- Năm trong mã đơn `SS-YYYY-…` theo giờ Việt Nam (`strideshop.ordering.business-zone`), không theo UTC.
- Cookie: thuộc tính `Secure` bật bằng `strideshop.web.cookie-secure` (thay `strideshop.cart.cookie-secure`), dùng chung cho `cart_id` và `order_access`.
- Frontend lưu dấu vân tay của body đặt đơn trong `sessionStorage` thay vì cả body (có email, địa chỉ).

### Added

- **Trả bằng thẻ trên web và trang xác nhận đầy đủ** (WEB-11; FR-CHK-01, FR-CHK-06, BD-14): chọn "Thẻ" ở bước 3 → đặt đơn → trang nhập thẻ `/checkout/payment/{orderNumber}` với Stripe Payment Element (tiếng Việt). Tải lại trang vẫn trả tiếp được trong 1 giờ; cổng chưa trả lời thì có nút thử lại; thẻ bị từ chối thì ở lại thử thẻ khác. Trang xác nhận hiện trạng thái, dòng hàng, tiền, địa chỉ; đơn thẻ vừa trả thì tự hỏi lại tới khi webhook xác nhận `PAID` (tối đa 30 giây) rồi làm mới giỏ; đơn hết hạn/đã hủy nói rõ hàng đã nhả và tiền lỡ trừ được hoàn. Thông báo riêng cho `CHECKOUT_IN_PROGRESS`, `PREVIOUS_ORDER_PAID`, `PREVIOUS_ORDER_PAYMENT_PENDING`. Cấu hình `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY` (`frontend/.env.example`); không có key thì thẻ báo "chưa cấu hình", COD vẫn chạy. Thêm `@stripe/stripe-js`, `@stripe/react-stripe-js`.
- **Hết hạn giữ hàng và đơn thay thế** (ORD-07; FR-CHK-04, BD-09, BD-10): job mỗi phút (`ReservationExpiryJob`, ShedLock trên bảng `common.shedlock` — nhiều instance thì một instance chạy) đóng đơn thẻ quá 15 phút chưa trả, nhưng chỉ khi tiền không thể về nữa: hỏi Stripe trước; còn chờ trả thì hủy PaymentIntent (`Payment` `CANCELED`), nhả hàng, đơn `EXPIRED`; Stripe báo đã thu (webhook bị mất) thì ghi nhận `PAID` như webhook; đang `processing` hoặc Stripe lỗi thì để lần sau. Đặt lại từ cùng giỏ: đơn `PENDING_PAYMENT` cũ bị hủy (`CANCELLED`, PaymentIntent hủy ở Stripe, hàng được nhả) rồi mới giữ hàng cho đơn mới; đơn cũ vừa được trả → 409 `PREVIOUS_ORDER_PAID`; chưa chắc → 503 `PAYMENT_PROVIDER_UNAVAILABLE`. Job mỗi giờ xóa `Idempotency-Key` quá 24 giờ. `V12__reservation_expiry.sql` (`common.shedlock`, cột `inventory.reservation.expiry_check_after`), `V13__one_pending_order_per_cart.sql` (index `uk_orders_pending_cart`). Cấu hình: `strideshop.scheduling.enabled` (`SCHEDULING_ENABLED`), `strideshop.ordering.expiry.{interval,batch-size}`, `strideshop.idempotency.cleanup-cron`.
- **Webhook Stripe** (ORD-06; FR-CHK-07, FR-CHK-08, BD-11, BD-13, BD-14): `POST /api/v1/webhooks/stripe` kiểm chữ ký `Stripe-Signature` bằng `STRIPE_WEBHOOK_SECRET` (sai, thiếu, quá 5 phút hoặc chưa cấu hình secret → 400 `INVALID_WEBHOOK_SIGNATURE`, không đụng DB). `payment_intent.succeeded` → đơn `PAID`, `Payment` `SUCCEEDED`, trừ kho thật (commit reservation), trong một transaction cùng dòng dedupe `ordering.processed_webhook_event`: gửi lại hay gửi đồng thời cùng sự kiện chỉ có tác dụng một lần. `payment_intent.payment_failed` chỉ ghi log, đơn vẫn chờ. Đơn chưa thấy → 500 để Stripe gửi lại. Tiền về khi đơn đã `EXPIRED`/`CANCELLED` → hoàn toàn bộ qua cổng (gọi ngoài transaction, idempotency key `refund-<pi>`), `Payment` `REFUNDED`, đơn giữ nguyên (ADR-0010). `V11__stripe_webhook.sql`: bảng dedupe, `payment.status` thành `PENDING | SUCCEEDED | CANCELED | REFUNDED`, cột `orders.cart_id`.
- **Domain event trong app** (TD-10): `DomainEventPublisher` (`common`) phát event sau khi lưu đơn; `OrderEventsListener` (`ordering/infrastructure/event`, sau commit, transaction riêng) xóa giỏ và gửi xác nhận đơn khi đơn COD được đặt hoặc đơn thẻ được trả. Xác nhận đơn M3 ghi ra log (`OrderNotificationPort`, D-8).

- **Checkout trên web, bước 1–3 + COD** (WEB-10, FR-CHK-01): nút "Thanh toán" ở `/cart`; `/checkout` gồm thông tin giao hàng → giao hàng → thanh toán (bước ở `?step=`), báo lỗi tiếng Việt từng ô (React Hook Form + Zod), tóm tắt đơn do server tính. Bấm "Đặt hàng" nhiều lần hay mạng chập chờn vẫn một đơn: `Idempotency-Key` gắn với nội dung đơn, giữ trong `sessionStorage`. Thiếu hàng → về giỏ, dòng thiếu được đánh dấu. Trang xác nhận tối giản `/checkout/confirmation/{orderNumber}`. Thẻ hiện là "Sắp có" (WEB-11).

- **Thanh toán thẻ: Stripe PaymentIntent** (ORD-05, FR-CHK-06): đơn `CARD` nhận `payment.clientSecret` trong response của `POST /api/v1/checkout/orders` và một dòng `ordering.payment` (`PENDING`, đúng bằng tổng đơn). Cổng qua `PaymentGatewayPort`: `stripe-java` khi có `STRIPE_SECRET_KEY` (idempotency key Stripe = id đơn, metadata `orderNumber`), cổng giả `FAKE` khi không có key. Test adapter Stripe bằng WireMock, không gọi mạng. Key local: chép `backend/.env.example` thành `backend/.env` (profile `local` tự đọc).
- **Trang xác nhận đơn của guest** (ORD-05, M3 plan D-10): đặt đơn trả cookie HttpOnly `order_access` (token ngẫu nhiên 256 bit, DB chỉ giữ SHA-256, 1 giờ); `GET /api/v1/checkout/orders/{orderNumber}` trả chi tiết đơn khi cookie khớp, không thì 404 `ORDER_NOT_FOUND`. `Location` của đơn mới trỏ về địa chỉ này. Gửi lại cùng `Idempotency-Key` trả lại cả cookie. `V8__card_payment.sql`.

- **`Idempotency-Key` cho đặt đơn** (ORD-04, FR-CHK-05): `POST /api/v1/checkout/orders` bắt buộc header UUID; gửi lại cùng key + cùng body trong 24 giờ nhận lại đúng response cũ (header `Idempotent-Replayed: true`), không đặt thêm đơn, không giữ hàng lần hai. Khác body → 422 `IDEMPOTENCY_KEY_REUSED`; đang xử lý → 409 `REQUEST_IN_PROGRESS`; thiếu key → 400 `IDEMPOTENCY_KEY_REQUIRED`. Bảng `common.idempotency_key` (`V7`); nhánh lỗi 422 mới (`UnprocessableException`).

- **Đặt đơn** (ORD-03): `POST /api/v1/checkout/orders` — giữ hàng tất cả hoặc không cho cả giỏ rồi tạo đơn trong một transaction; COD xác nhận ngay, trừ kho và xóa giỏ; thẻ chờ thanh toán 15 phút. 409 `INSUFFICIENT_STOCK` liệt kê mọi SKU thiếu (`shortages`). `inventory` lưu lượt giữ hàng (`ReservationPersistenceAdapter`) và có `CommitReservationUseCase`; `ordering` lưu đơn (`OrderPersistenceAdapter`), cấp mã `SS-YYYY-NNNNNN` từ sequence; `cart` có `ClearCartUseCase`. `CheckoutConcurrencyIT`: 20 người cùng mua 5 đôi cuối → đúng 5 đơn.

- **Tính thử tổng tiền checkout** (ORD-02): `POST /api/v1/checkout/quote` — giỏ từ cookie, giá hiện tại của catalog, tạm tính / giảm giá / phí giao hàng / tổng tính ở server (FR-CHK-09); miễn phí giao hàng từ 2.000.000 ₫, dưới đó 30.000 ₫, đổi qua `strideshop.pricing.shipping.*` (FR-CHK-10). Lỗi 409 `CART_EMPTY`, `CART_ITEM_UNAVAILABLE`. `pricing` có tầng application (`QuotePriceUseCase`) để module khác không gọi thẳng domain; `cart` mở `CartQueryUseCase.items`; tóm tắt SKU của catalog thêm `categoryId`, `promotionExcluded`.

- **Schema đặt hàng** (ORD-01): `V5__ordering.sql` — schema `ordering` với `orders` (địa chỉ, tiền, trạng thái chụp lại lúc đặt; CHECK `total = subtotal − discount + shipping_fee`, định dạng mã `SS-YYYY-NNNNNN`), `order_line` (snapshot tên/màu/size/ảnh/giá, 1–5 đơn vị), `order_status_history`, sequence `order_number_seq` 1..999999 không quay vòng. `V6__inventory_reservation.sql` — `inventory.reservation` (mỗi đơn một lượt giữ hàng) + `reservation_line`, index một phần cho job hết hạn (19,6 ms → 0,065 ms trên 500 nghìn dòng, `docs/perf/reservation-expiry.md`). `OrderingSchemaIT` kiểm từng ràng buộc.

### Fixed

- Sửa sau deep review (REV-02, `docs/reviews/2026-12-12-ord07-arch01.md`): hai lần đặt đơn thẻ cùng lúc từ một giỏ không còn cùng thành đơn chờ (index `uk_orders_pending_cart` UNIQUE, lần sau → 409 `CHECKOUT_IN_PROGRESS`); thay đơn khóa trước mọi SKU liên quan theo một thứ tự (hết deadlock nhả-rồi-giữ); trừ kho theo thứ tự SKU; job hết hạn hoãn 5 phút các đơn chưa đóng được (cột `inventory.reservation.expiry_check_after`) để chúng không lấp mãi lô 50; webhook trả tiền đúng lúc đóng đơn → 409 `PREVIOUS_ORDER_PAID` thay vì 500; lần thử của cổng khác (đổi cổng) không còn làm hỏng job và đặt lại; không còn trả `clientSecret` của PaymentIntent đã hủy khi hai request mở bước trả tiền chồng nhau.
- Sửa sau khi đo tải (REV-03, `docs/reviews/2026-12-13-checkout-load.md`): nhiều đơn cùng lúc không còn làm treo backend (xóa giỏ và gửi xác nhận chạy trên thread riêng sau commit); sửa giỏ rồi đặt lại không còn nhận kết quả của giỏ cũ; bấm "Thêm vào giỏ" liên tục không còn làm số trên mini-cart sai; lỗi lúc lưu `Idempotency-Key` không còn trả 500 cho đơn đã đặt xong; connection pool khai báo rõ, chờ tối đa 5 giây, đổi cỡ bằng `DB_POOL_SIZE`.
- Stripe lỗi hoặc quá giờ trả **503 `PAYMENT_PROVIDER_UNAVAILABLE`** thay vì 500 (nhánh lỗi mới `ServiceUnavailableException`); đơn COD hoặc không còn chờ thanh toán → 409 `ORDER_NOT_PAYABLE` (REV-01).
- Thêm vào giỏ một size đang hết hàng → 409 `OUT_OF_STOCK`, giỏ giữ nguyên (CART-04, FR-CAT-05).
- DB chỉ nhận tiền `VND` ở colorway, đơn, thanh toán (`V9__single_currency.sql`, BD-05): trước đó một colorway tiền khác làm checkout 500.
- ArchUnit kiểm thêm: module không phụ thuộc vòng, `common` không phụ thuộc module nghiệp vụ.
- OpenAPI: record lồng của chi tiết đơn và thanh toán đổi tên (`ShippingAddressResponse`, `OrderLineResponse`, `PaymentResponse`) để không đè schema `Address` của request đặt đơn (ORD-05).
- **Sửa đồng thời → 409** (TD-08): hai request cùng sửa một giỏ (hoặc đơn) không còn trả 500; `GlobalExceptionHandler` đổi lỗi optimistic lock thành 409 `CONCURRENT_MODIFICATION` để client tải lại và thử lại.

## [0.3.0] - 2026-12-11

Mốc **M2 — Frontend shop**: khách duyệt cửa hàng trên web Next.js và thêm vào giỏ — mega menu, PLP lọc/sắp xếp/phân trang đồng bộ URL (có sheet lọc trên mobile), PDP chọn màu và size, mini-cart và trang giỏ; backend có Cart API cho guest. Số đo Lighthouse đầu tiên ở `docs/perf/web-vitals.md`.

### Added

- **Khởi tạo frontend** (WEB-01): `frontend/` Next.js 16.5 (App Router, Cache Components, TypeScript strict), Tailwind 4, shadcn/ui (Radix), TanStack Query; layout shop (Header có chỗ cho menu và icon giỏ, Footer), design tokens; `lib/api/client.ts` bọc `fetch`, đổi problem+json thành `ApiError`; rewrite `/api/v1/*` tới backend. Types API sinh từ `frontend/openapi.json` (`pnpm gen:api`), file này do `OpenApiExportIT` của backend ghi và kiểm tra. CI `frontend.yml`: lint, format, typecheck, Vitest, build (không cần backend).

- **Ảnh giữ chỗ cho dữ liệu seed** (WEB-08, D-4): route `/seed-img/{shoe|apparel}/{họ màu}/{mã}/{n}.svg` vẽ hình giày/áo chung chung theo màu colorway, cache `immutable`; seed ghi URL này theo `strideshop.seed.image-base-url` (mặc định `http://localhost:3000/seed-img`). DB đã seed trước đó chạy `infra/docker/dev-seed-images.sql`.
- **Mega menu** (WEB-02): header lấy `GET /categories/tree` (cache 300 s, lấy khi có request nên `next build` không cần backend); desktop là NavigationMenu (rê chuột hoặc bàn phím, `aria-expanded`, Esc đóng) Men/Women/Kids › Shoes/Clothing › lá, mobile là sheet; link tới `/{slug}`. API lỗi thì header vẫn hiện, chỉ thiếu menu.
- **PLP** (WEB-03): `/categories/{slug}` render ở server, breadcrumb, tiêu đề kèm tổng số, lưới `ProductCard` (ảnh, rê chuột đổi ảnh 2, giá/giá sale/% giảm, số màu, badge, "Hết hàng"), phân trang `?page=` (đếm từ 1), title/description/canonical; danh sách cache 60 s. `lib/money.ts` là chỗ duy nhất format tiền.
- API PLP: thẻ có thêm `hoverImageUrl` (ảnh thứ 2 của colorway, `null` nếu không có).
- **Lọc và sắp xếp PLP đồng bộ URL** (WEB-04, FR-SRCH-04): `search/lib/filters.ts` đọc/ghi giới tính, dòng, môn, màu, size, khoảng giá, đang giảm giá, sắp xếp, trang ↔ query string (dạng chuẩn, giá trị lạ bị bỏ, đổi bộ lọc về trang 1); sidebar lọc áp dụng ngay, "Bộ lọc đang chọn" + "Xóa tất cả", chọn cách sắp xếp. Chia sẻ link, back/forward ra đúng kết quả.
- **Bộ lọc trên mobile** (WEB-04 co giãn): nút "Lọc (n)" mở sheet; chọn trong sheet chỉ đếm lại số kết quả, "Xem N sản phẩm" mới áp dụng.
- **PDP** (WEB-05): `/products/{slug}/{mã}` render ở server, cache 600 s; slug sai chuyển về URL đúng, mã không có → trang không tìm thấy. Gallery (nút và phím mũi tên), chọn màu đổi URL không tải lại trang, `SizeSelector` (size hết hàng gạch và `aria-disabled`, "Chỉ còn vài size"), giá, badge, mô tả; tồn kho tải lại ở client. "Thêm vào giỏ" bắt buộc chọn size (FR-CART-02). Title, description, canonical, Open Graph.
- **Home** (WEB-06): banner, lối vào Nam/Nữ/Trẻ em, dải "Hàng mới" 8 thẻ (`sort=newest`, cache 300 s).
- **Cart API cho guest** (CART-01): `GET /api/v1/cart`, `POST /cart/items`, `PATCH`/`DELETE /cart/items/{skuId}`, `GET /cart/count`. Cookie `cart_id` HttpOnly, `SameSite=Lax`, 30 ngày, tạo ở lần thêm đầu; cookie sai hoặc giỏ đã mất → giỏ rỗng. Thêm lại cùng SKU thì cộng dồn, tối đa 5 (409 `CART_LINE_LIMIT_EXCEEDED`); `SKU_NOT_FOUND`, `CART_ITEM_NOT_FOUND`. Tên, ảnh, giá luôn lấy hiện tại từ catalog qua `SkuSummaryQueryUseCase`. `V4__cart.sql` (schema `cart`).
- **SEO** (WEB-07): JSON-LD `Product` + `Offer` + `BreadcrumbList` trên PDP, `BreadcrumbList` trên PLP; `/sitemap.xml` (trang chủ, danh mục, mọi colorway, cache 1 ngày) và `/robots.txt`.
- **Add to Bag, mini-cart, trang giỏ** (CART-02): "Thêm vào giỏ" ở PDP tăng số mini-cart ngay (optimistic), API từ chối thì trả số về và báo lỗi bằng toast; header có `MiniCart` đọc `GET /cart/count`; `/cart` liệt kê dòng (ảnh, tên, màu, size, giá), đổi số lượng 1–5, xóa, tạm tính, giỏ trống; dòng sản phẩm đã ngừng bán vẫn hiện để xóa.

### Changed

- **Cấu trúc frontend** (WEB-09, [ADR-0009](docs/adr/0009-frontend-structure.md)): `src/{app,features,shared}`, feature theo module backend (`catalog`, `search`, `cart`, `devseed`) cùng một khuôn thư mục, tên file kebab-case, test trong `__tests__/`, ESLint chặn import sai chiều. URL dựng ở `shared/lib/routes.ts`, câu chữ ở `shared/i18n`, cấu hình lọc ở một file.
- API giỏ trả thêm `maxQuantityPerLine` (giới hạn BD-06) để frontend không chép hằng số.
- `CART_LINE_LIMIT_EXCEEDED` đổi từ 400 sang 409 (xung đột với số đã có trong giỏ, BD-06).
- Backend `0.3.0`; OpenAPI xuất có thứ tự khóa cố định; trường có thể `null` (`sale`, `discountPercent`, `imageUrl`, `description`) đánh dấu `nullable`.

### Fixed

- PLP: thêm `h2` ẩn trước lưới sản phẩm để thứ bậc tiêu đề không nhảy từ `h1` sang `h3` (Lighthouse accessibility 98 → 100).

## [0.2.0] - 2026-12-11

Mốc **M1 — Catalog & PLP (backend)**: domain M0 chạy trong Spring Boot 4 + PostgreSQL; API cây danh mục, trang chi tiết và danh sách sản phẩm (lọc, sắp xếp, phân trang) trên 1.500 sản phẩm seed; giữ hàng chống bán lố ở mức DB.

### Added

- **API danh sách sản phẩm — PLP** (CAT-05, CAT-06, [ADR-0008](docs/adr/0008-search-read-model.md)): `GET /api/v1/products` lọc theo `category` (cả cây con), `gender`, `line`, `color`, `sport`, `size` (chỉ size còn hàng), `priceMin`/`priceMax` theo giá hiệu lực, `onSale`; sắp `price_asc`/`price_desc`/`newest`/`top_sellers` (luôn có `id` làm khóa phụ); phân trang `page`/`pageSize` (mặc định 48, tối đa 96), chỉ trả sản phẩm `PUBLISHED`; tham số sai → 400 `VALIDATION_FAILED`. Truy vấn nằm trong module mới `search` (read model, được đọc bảng `catalog` và `inventory`).
- **Dữ liệu seed + index PLP** (CAT-07): profile `seed` sinh 1.500 sản phẩm (~36.000 SKU, có tồn kho, giá sale, badge, `sold_count`) qua domain, lặp lại được theo `strideshop.seed.random-seed`; `V3__plp_indexes.sql` thêm index giá hiệu lực. Đo `EXPLAIN (ANALYZE, BUFFERS)` + pgbench: p95 ở DB 3,3–7,6 ms ([docs/perf/plp-query.md](docs/perf/plp-query.md)).
- **API trang chi tiết sản phẩm** (CAT-04): `GET /api/v1/products/{colorwayCode}` trả sản phẩm, colorway đang xem (ảnh, giá list/sale/% giảm, badge kể cả NEW, size kèm `IN_STOCK`/`OUT` từ inventory) và các colorway khác; sản phẩm chưa publish → 404 `PRODUCT_NOT_FOUND`.
- **Tồn kho trong DB + giữ hàng chống bán lố** (INV-01): `V2__inventory.sql` (`stock_item` với `CHECK (on_hand - reserved >= 0)`, `inventory_movement`); `ReserveStockUseCase` giữ hàng bằng một câu UPDATE có điều kiện mỗi dòng, khoá SKU tăng dần trong một transaction, thiếu thì báo đủ mọi dòng và rollback; `GetAvailabilityUseCase` cho catalog. Spike: 100 người tranh 10 đôi → đúng 10 thành công, không deadlock ([docs/perf/reserve-spike.md](docs/perf/reserve-spike.md)).
- **API cây danh mục** (CAT-03): `GET /api/v1/categories/tree` trả cây Gender › Category › Sub-category, sắp theo `sort_order`, `Cache-Control: max-age=300, public`. Use case, service, controller đầu tiên của dự án theo khuôn docs/15.
- **Lỗi chuẩn problem+json + OpenAPI** (CAT-08): `GlobalExceptionHandler` đổi mọi lỗi (nghiệp vụ, Spring MVC, lỗi không lường trước) thành `application/problem+json` có `code`, `requestId`, `errors` cho validate; lỗi 500 không lộ chi tiết. `X-Request-Id` trên mọi response và trong log. springdoc-openapi: `/v3/api-docs`, Swagger UI ở profile `local`.
- **Lưu catalog vào PostgreSQL** (CAT-02): JPA entity cho `product`, `colorway` (+ ảnh, badge), `sku`, `category`; `ProductPersistenceAdapter`, `CategoryPersistenceAdapter` tự map entity ↔ domain, lưu lại chỉ ghi dòng thật sự đổi. Thêm `Product.description` và aggregate `Category` (slug/path dẫn xuất từ danh mục cha). Hibernate chỉ `validate` schema, Flyway vẫn là nguồn sự thật.
- **Luật kiến trúc** (INF-06, viết lại ở INF-07): ArchUnit kiểm tra `infrastructure → application → domain` trong từng module, domain không dùng Spring/JPA, module khác chỉ vào qua `application`.
- **PostgreSQL + Flyway cho catalog** (CAT-01): `V1__catalog.sql` tạo schema `catalog` (`category`, `product`, `colorway`, `colorway_image`, `colorway_badge`, `sku`) với CHECK/UNIQUE khớp quy tắc domain; Docker Compose PostgreSQL 16 ở cổng `55432`; profile `local` kết nối vào đó.
- **Integration test trên PostgreSQL thật**: Testcontainers 2 + Failsafe (`*IT`), annotation `@IntegrationTest` dùng chung một context/container; `./mvnw verify` giờ cần Docker.
- **Khung Spring Boot 4.2** (INF-05, [ADR-0006](docs/adr/0006-spring-boot-4.md)): `StrideShopApplication`, cấu hình theo profile (`local`, `test`), bean `Clock` UTC dùng chung, Actuator `health`/`info` (chỉ mở hai endpoint này), virtual threads, lỗi dạng `ProblemDetail`. Version `0.2.0-SNAPSHOT`.
- Kế hoạch M1 — Catalog & PLP (`docs/sprints/m1-plan.md`): 3 sprint, 11 story, quyết định cần chốt (Spring Boot 4, dựng lại aggregate, PLP trong module `search`).

### Changed

- **Đồng bộ response với A1A**: API thành công bọc `{ "data": … }` (`UIApiResponse`), danh sách phân trang trả `UIPageResponse` phẳng (`number`, `size`, `totalElements`, `totalPages`, `numberOfElements`, `content`); controller đổi View sang `uidto/response/…Response`. Áp dụng cho cả `GET /categories/tree` và `GET /products/{colorwayCode}` đã có. Lỗi vẫn là `problem+json`.
- **Phân trang theo A1A** (`UIPageRequestInput`): `page` đếm từ 1, `pageSize` vượt 96 thì kẹp về 96 thay vì báo lỗi. Tham số cỡ trang tên `pageSize`, không phải `size`, vì `size` là size giày/áo.
- Seed tách theo khuôn `dataseed` của A1A: use case, port, adapter JDBC, runner.
- **Backend theo khuôn A1A-T-Pro** (INF-07, [ADR-0007](docs/adr/0007-a1a-code-style.md)): package `domain/{model,event,exception,service}`, `common/` thay `shared/`; aggregate là class + Lombok (`@Getter`, `@Builder` trên `rehydrate` để dựng lại từ DB); id là `UUID` (bỏ `ProductId`, `OrderId`, `CartId`, `ReservationId`, `SkuId`); mỗi lỗi nghiệp vụ một exception class (mã lỗi giữ nguyên); domain event `…Event` qua `AggregateRoot.pullDomainEvents()`, chỉ mang kiểu thường để module khác nghe được; `Colorway` có `id`; format google-java-format AOSP. Không đổi nghiệp vụ.
- Docs khớp lại với code `v0.1.1`: điều kiện hủy đơn ở docs/01 (thêm `CONFIRMED_COD`), sơ đồ Catalog ở docs/03 (kiểu của `Sku`, `Colorway`, `Product`), JUnit 6, CHANGELOG viết tay, trạng thái M0 ở docs/13–14, comment workflow CI về branch protection.
- docs/14 viết lại theo khuôn mới, thêm docs/15 (template mẫu cho từng loại file): cấu trúc module, quy ước đặt tên, kiểm tra đầu vào bằng `Preconditions` chỉ ở factory, JPA cho ghi và `JdbcClient` cho truy vấn đọc phức tạp.
- Thêm nợ kỹ thuật TD-07: thanh toán tới muộn sau khi đơn đã `EXPIRED`.

## [0.1.1] - 2026-12-10

### Fixed

Phát hiện khi review lại toàn bộ M0:

- **Đơn COD không có thời điểm trừ kho**: `OrderPlaced` mang thêm `paymentMethod` để inventory commit reservation ngay với đơn COD (trước đây reservation sẽ hết hạn sau 15 phút trong khi đơn COD không thể chuyển sang `EXPIRED`).
- `OrderCancelled` mang `previousStatus` để inventory biết nên release (chưa trừ kho) hay restock (đã trừ kho, kể cả đơn COD).
- Nhận lại hàng trả (`markReturned`) giờ bật `refundRequired` và phát `OrderReturned` (restock + hoàn tiền); trước đây không ai được báo.
- `Reservation` có `orderId` như thiết kế ở docs/03 và bảng `reservation.order_id` ở docs/05; `StockReserver.reserveAll` nhận thêm `orderId`.
- `Money.discountPercentFrom` từ chối giá cao hơn giá gốc (trước đây trả số âm làm tròn sai) và chặn tràn số.

### Changed

- Docs khớp lại với code: FR-ORD-06/07 gồm `CONFIRMED_COD`; sơ đồ `Order`, `Reservation`, `StockItem`, chuỗi tính giá, bảng domain event ở docs/03; cấu trúc module ở docs/14; nợ kỹ thuật TD-06 (dựng lại aggregate từ DB).

## [0.1.0] - 2026-12-10

Mốc **M0 — Nền móng domain**: toàn bộ quy tắc nghiệp vụ cốt lõi bằng Java thuần, có test, chưa có Spring/DB/UI.

### Added

- **Shared kernel**: `Money` (lưu đơn vị nhỏ nhất, chặn cộng khác loại tiền, % giảm giá làm tròn half-up), `Email`, `SkuId`, `DomainException` với mã lỗi ổn định.
- **Catalog**: `Product`, `Colorway`, `Sku`, `Size`, `Slug`, `ArticleCode`, badge (badge "New" tự hết hạn sau 30 ngày), quy tắc publish, cờ `promotionExcluded` (DOM-01, DOM-02).
- **Inventory**:
  - `StockItem` với bất biến `0 ≤ reserved ≤ onHand` cho reserve/release/commit/restock/adjust (DOM-03).
  - `Reservation` giữ hàng 15 phút và `StockReserver` giữ hàng all-or-nothing, báo mọi SKU thiếu, xử lý theo thứ tự SKU giống PostgreSQL (DOM-07).
- **Ordering**:
  - `Order` aggregate với state machine 10 trạng thái, lịch sử `StatusChange`, hoàn tiền khi hủy đơn đã trả, đổi trả trong 30 ngày, domain events qua `pullEvents()` (DOM-04).
  - `OrderLine` snapshot, `OrderCharges`, `ShippingAddress` (chuẩn hóa số điện thoại VN), `OrderNumber` dạng `SS-YYYY-NNNNNN` (DOM-06).
- **Pricing**: `PriceCalculator` chạy chuỗi `PricingRule` (Subtotal → PromoCode → Shipping); `PromoCode` giảm % hoặc số tiền cố định, có thời hạn, giới hạn lượt dùng, đơn tối thiểu, phạm vi danh mục; miễn phí ship cho member hoặc từ ngưỡng (DOM-05).
- **Cart**: `Cart` tối đa 5 mỗi SKU, đổi/xóa dòng, gộp giỏ guest khi đăng nhập và báo SKU bị cắt; không lưu giá (DOM-08).
- **Chất lượng**:
  - ArchUnit kiểm tra domain không phụ thuộc framework, module chỉ gọi nhau qua `api`/`shared`, không có vòng.
  - JaCoCo gate 80% line + branch.
  - Spotless (google-java-format).
  - PIT mutation testing, gate 80%, điểm hiện tại 98% (QA-01).
- **CI/DevOps**:
  - GitHub Actions: job `verify` và `mutation` chạy trên mọi PR.
  - Dependabot cho Maven và GitHub Actions; badge CI.
  - Hook `.githooks/pre-push` chặn push thẳng lên `main` (INF-01..04).
- **Tài liệu**: bộ docs SWE từ khảo sát yêu cầu tới kiến trúc (docs 00–14), 5 ADR, kế hoạch và retro M0, báo cáo mutation testing.

### Changed

- Gộp PR bằng rebase thay cho squash: lịch sử `main` thẳng, giữ từng commit.

### Dependencies

- Maven 3.10.2 (wrapper), JUnit 6.1.3, maven-compiler-plugin 3.16.0, maven-surefire-plugin 3.6.1.
- `actions/checkout` v7, `actions/setup-java` v6, `actions/upload-artifact` v7.

[Unreleased]: https://github.com/hungle123-dev/strideshop/compare/v0.3.0...HEAD
[0.3.0]: https://github.com/hungle123-dev/strideshop/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/hungle123-dev/strideshop/compare/v0.1.1...v0.2.0
[0.1.1]: https://github.com/hungle123-dev/strideshop/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/hungle123-dev/strideshop/releases/tag/v0.1.0
