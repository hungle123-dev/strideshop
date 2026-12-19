# Review luồng và kỹ thuật — mỗi bài toán một cơ chế (2026-12-18)

Review trước khi làm tiếp M6. Câu hỏi dẫn đường: **mỗi bài toán của shop có đúng một cơ chế giải không, và cơ chế đó có đúng là thứ sinh ra cho bài toán đó không?** Một cơ chế đặt sai chỗ thường lộ ra theo hai cách: khách thấy điều vô lý (đơn "Đã hủy" mà họ không hủy, câu lỗi nhắc "tab khác"), hoặc sinh ra một cơ chế thứ hai để vá nó.

Phạm vi: mọi trang của shop và admin, các service backend nằm trên đường đi, `common/messaging/**` (outbox, RabbitMQ), các job, ranh giới transaction quanh mọi lời gọi mạng. Nhánh `feat/rabbitmq` (sau EVT-01, đang làm EVT-02).

Cách làm: đọc code; chạy bộ E2E; chạy 7 kịch bản thăm dò (P1–P7) trên stack thật (PostgreSQL, RabbitMQ, backend jar, frontend bản production). Bằng chứng ghi `P-n` là đã chạy thật, ghi "code" là đọc code. Các case sửa ở **REV-07**.

**Kết luận**:

- Phần lõi đúng: không bán quá số hàng, không đặt trùng đơn, không mất tiền, không gọi mạng khi đang giữ transaction.
- Có **một lỗi thật nặng**: đặt ra đơn khác với đơn khách đã nhìn thấy (U-1).
- Gốc của phần lớn độ phức tạp là **một quyết định của M3**: hàng còn nằm trong giỏ khi đơn thẻ chờ trả. Quyết định đó kéo theo một bộ máy "thay đơn cũ", ba mã lỗi, hai ràng buộc DB và một cơ chế phía web để vá.
- Đổi lại quyết định đó (Q-1, Q-2) thì gỡ được cả cụm, và mỗi bài toán còn lại đúng một cơ chế (§1).

**Trạng thái (2026-12-18)**: đã sửa ở REV-07, gộp 07a, 07b và phần backlog của §7 thành một lượt ([ADR-0016](../adr/0016-cart-leaves-at-order.md)). Để lại có chủ ý: A-2 (làm trong NOTI-01/EMAIL-01, lúc có SMTP thật), A-6 (M7), A-7 (PAY-01). **2026-12-20**: A-2 đã sửa ở NOTI-01 (`worksOutsideDatabase`, email chọn theo sự kiện), A-7 ở PAY-01. Sửa nhận định khi làm: T-5/Q-5 nhẹ hơn đã ghi, xem dòng T-5.

## 1. Bài toán và cơ chế

Bảng này là trục của cả bản review. Cột "Điều chỉnh" trỏ tới mục chi tiết.

| # | Bài toán | Cơ chế đúng | Hiện tại | Điều chỉnh |
|---|---|---|---|---|
| B-1 | Hai người cùng mua đôi cuối | Khóa dòng tồn kho theo một thứ tự SKU, giữ hàng tất cả hoặc không, `CHECK (on_hand - reserved >= 0)` ở DB | Đúng như vậy | Giữ |
| B-2 | Bấm Đặt hàng hai lần, hoặc mất mạng rồi bấm lại | `Idempotency-Key` + lưu câu trả lời cùng commit với đơn | Đúng | Giữ; bỏ phần ghép `cart-revision` vào key (T-1) |
| B-3 | **Đặt đúng giỏ khách đang nhìn** | Điều kiện theo phiên bản: gửi phiên bản giỏ đã thấy, server so | **Thiếu**: chỉ so tổng tiền; web vá bằng `cart-revision` | `expectedCartVersion` (U-1, T-1) |
| B-4 | Hai tab đặt cùng một giỏ | **Cùng cơ chế với B-3**: phiên bản giỏ + khóa lạc quan của giỏ, vì đặt đơn làm đổi giỏ trong cùng transaction | Ba cơ chế: `uk_orders_cart_version`, `uk_orders_pending_cart`, thay đơn cũ (BD-09) | Bỏ cả ba sau Q-1, Q-2 (§2.1) |
| B-5 | Giá đổi giữa lúc xem và lúc đặt | `expectedTotal` (BD-12). Giỏ không lưu giá (BD-08), nên giá đổi **không** làm đổi phiên bản giỏ: đây là bài toán khác B-3 | Đúng | Giữ, đứng cạnh `expectedCartVersion` |
| B-6 | Đặt xong thì giỏ không còn món đó | Cùng transaction với đơn: một sự thật nghiệp vụ, cùng đúng hoặc cùng sai | Bất đồng bộ qua outbox → RabbitMQ; web đoán lúc nào xong | Q-2, T-3 |
| B-7 | Đơn kết thúc mà chưa trả thì hàng về giỏ | Cùng transaction đóng đơn: khách bấm "Đổi cách thanh toán" là đang chờ checkout có hàng | Không có (hàng chưa từng rời giỏ) | Q-1, §2.1 |
| B-8 | Phản ứng phụ không ai đứng chờ: email, đếm số đã bán | Outbox (ghi cùng commit, gửi sau, ít nhất một lần, bên nhận chống lặp) | Đúng, nhưng đang mang thêm việc dọn giỏ (B-6) | Còn đúng hai bên nhận: `order-confirmation`, `sales-count` |
| B-9 | Phân phối sự kiện cho nhiều bên nhận, thử lại riêng, queue lỗi riêng | Với một app và hai bên nhận, outbox + job đọc là đủ (M6 Q-2 tự ghi) | RabbitMQ (EVT-02) | Giữ, lý do duy nhất là học (Q-6); dùng cho đúng (A-1, A-4) |
| B-10 | Tiền có thể về muộn, đơn sắp hết hạn | Hỏi cổng trước khi đóng đơn (BD-10), hoàn tự động nếu tiền vẫn về (BD-11), webhook chống lặp | Đúng | Giữ |
| B-11 | Không chờ mạng khi đang giữ transaction | Gọi cổng ngoài transaction, ghi DB bằng transaction ngắn | Đúng với Stripe. **Sẽ sai** với SMTP ở EMAIL-01 | A-2 |
| B-12 | Màn hình của nhiều tab cùng thấy một giỏ | Báo giữa các tab (`BroadcastChannel`) + dữ liệu dễ đổi thì không cache | Không có; giỏ cache 30 giây | U-3, T-8 |
| B-13 | Bấm "Thêm vào giỏ" liên tục, response về lẫn thứ tự | Cho các lượt chạy **lần lượt** (`scope` của mutation) | Đếm số lượt đang chạy, lượt cuối đọc lại giỏ; TD-22 vẫn còn | T-4 |
| B-14 | Hai admin cùng sửa một sản phẩm | Phiên bản của sản phẩm (đây là chỗ `ETag`/`If-Match` đúng nghĩa: đích của `PATCH` chính là sản phẩm) | `version` trong body | Giữ; muốn luyện `ETag` thì làm ở đây |
| B-15 | Nhiều tab cùng đổi refresh token | Một token chỉ đổi một lần; xếp hàng giữa các tab | `navigator.locks` (xếp hàng cả đăng nhập, đăng xuất) + ân hạn `RACED` ở server cho trình duyệt không có khóa | Giữ: hai lớp giải hai bài toán (§5) |
| B-16 | Job chạy trên nhiều instance | ShedLock cho job theo lô; `SKIP LOCKED` cho outbox | Đúng | Giữ |
| B-17 | Lý do hủy đơn để nhân viên đọc, lọc, thống kê | Mã ổn định, web dịch | Chữ tiếng Anh ghi cứng | T-5 |
| B-18 | Phí giao hàng, ngưỡng miễn phí | Một nguồn sự thật ở server | Hai nguồn: biến môi trường và 5 chỗ ghi cứng ở web | U-12 |
| B-19 | Sự kiện còn trong queue khi đổi code | Luật tương thích của payload | Không có luật | A-3 |

## 2. Quyết định

Chủ dự án giao cho người review chốt theo nghiệp vụ (2026-12-18). ✅ là phương án đã chọn.

| # | Câu hỏi | ✅ Đã chốt | Vì sao | Không chọn |
|---|---|---|---|---|
| Q-1 | Hàng rời giỏ lúc nào? | **Lúc đặt đơn, cho cả COD lẫn thẻ** | Giỏ là "đang định mua", đơn là "đã chốt mua". Bấm Đặt hàng là đã chốt, dù tiền về ngay (thẻ) hay về sau (COD). Đơn thẻ chưa trả là **việc mua chưa xong**; việc của nó là trả tiếp, hoặc bỏ thì hàng về lại giỏ. Shopee, Tiki, Lazada đều làm vậy | Giữ M3 D-6: phải giữ cả cụm ở B-4 chỉ để xử lý chuyện đặt lại từ cùng một giỏ |
| Q-2 | Bỏ hàng khỏi giỏ ở đâu? | **Trong transaction đặt đơn** (B-6) | Không thể lệch, kể cả `kill -9`. Tab khác sửa giỏ đúng lúc đặt thì 409 là đúng nghĩa: khách vừa đặt một giỏ đã đổi | Qua outbox (M6 D-1): đúng cho phản ứng phụ, sai cho việc là một phần kết quả của chính thao tác |
| Q-3 | Bản nháp checkout | **`sessionStorage`, đủ mọi ô**; xóa khi đặt xong và khi đăng xuất | Dữ liệu khách vừa tự gõ, trong tab của họ, tự mất khi đóng tab: rủi ro ngang với để trong bộ nhớ của trang. Phải xóa khi đăng xuất, vì tải lại trang không xóa `sessionStorage` | Không lưu gì (P6) |
| Q-4 | Số còn đặt được | **Mỗi dòng giỏ có `maxQuantity = min(5, tồn còn bán)`**, kèm "Chỉ còn N" khi N < 5 | Khách cần biết giới hạn trước khi chọn; trên 5 thì không nói gì, số tồn thật không lộ | Chọn xong mới báo lỗi |
| Q-5 | Lý do hủy: theo docs hay code? | **Theo docs: mã do hệ thống ghi** (`EXPIRED`, `CUSTOMER`), web dịch. Chữ tự do chỉ cho lý do nhân viên gõ. Sau Q-1 thì `SUPERSEDED` không còn phát sinh; đơn cũ trong DB đổi bằng migration | Lý do hủy là dữ liệu nghiệp vụ | Sửa docs theo code |
| Q-6 | RabbitMQ còn giải bài toán nào không, sau khi dọn giỏ rời khỏi outbox? | **Giữ EVT-02**, ghi rõ trong ADR-0015 rằng lý do là học (G4.11), không phải nhu cầu của shop. Đổi lại phải dùng cho đúng: xóa queue của bên nhận đã bỏ (A-1), queue chính có dead-letter (A-4) | M6 Q-2 đã chốt vì mục tiêu học; code gần xong. Ở quy mô này nó không giải bài toán nào mà outbox chưa giải (B-9) | Bỏ EVT-02, giữ outbox + job đọc: ít thứ phải vận hành nhất. Nên chọn nếu staging thiếu RAM |

### 2.1. Hệ quả của Q-1 và Q-2

| Việc | Cách làm |
|---|---|
| Đặt đơn | Trong **một** transaction: đọc giỏ (báo giá); so `expectedCartVersion` với phiên bản vừa đọc, lệch thì 409 `CART_CHANGED`; so `expectedTotal`; khóa kho; giữ hàng; lưu đơn; trừ đúng số đã mua khỏi giỏ (`Cart.takeOut`, có sẵn). Entity giỏ đọc lúc báo giá vẫn được JPA quản lý trong transaction đó, nên `@Version` khi lưu giỏ so với đúng phiên bản đã đọc: tab khác vừa đặt hay vừa sửa giỏ thì lần lưu này hỏng, cả đơn rollback, khách nhận `CART_CHANGED` |
| Hai tab đặt cùng giỏ | Do chính khóa lạc quan của giỏ ở dòng trên chặn. **Bỏ `uk_orders_cart_version`** (V22) và `CART_ALREADY_ORDERED`: cơ chế thứ hai cho cùng bài toán. Cột `orders.cart_version` không còn ai đọc thì bỏ cùng migration |
| Đơn thẻ chưa trả | Trang nhập thẻ và trang đơn có ba nút: **Thanh toán**, **Đổi cách thanh toán**, **Hủy**. "Đổi cách thanh toán" = hủy đơn chưa trả (hàng về giỏ, B-7) rồi mở checkout. Dùng lại đường hủy có sẵn, không thêm trạng thái `PENDING_PAYMENT → CONFIRMED_COD` |
| Khách vãng lai hủy đơn **chưa trả** | Cho phép, bằng cookie `order_access`. BD-15 cấm vãng lai tự hủy vì mã đơn cộng email dễ đoán; `order_access` là token bí mật, và đơn chưa trả thì không có tiền phải hoàn. Đơn đã trả hoặc COD: giữ BD-15 |
| Hàng về lại giỏ (B-7) | **Trong cùng transaction đóng đơn**, không qua outbox: khi khách bấm "Đổi cách thanh toán", checkout mở ngay sau đó phải thấy hàng. Chỉ khi đơn kết thúc mà **chưa từng trả tiền**: `EXPIRED` (job) hoặc hủy từ `PENDING_PAYMENT`. Gộp theo luật thêm vào giỏ, tối đa 5 mỗi size (`Cart.mergeFrom`). Thành viên: giỏ của tài khoản; vãng lai: `cart_id` của đơn; giỏ không còn thì bỏ qua. Đơn COD hoặc đơn đã trả rồi hủy **không** trả hàng về giỏ: khách đã mua xong rồi đổi ý |
| Gỡ | Cả cụm B-4: `PlaceOrderService` hỏi cổng trước khi đặt, `PendingOrderCloser.supersede`, khóa kho cho hàng của đơn cũ, `uk_orders_pending_cart`, `uk_orders_cart_version`, `CHECKOUT_IN_PROGRESS`, `PREVIOUS_ORDER_PAID`, `PREVIOUS_ORDER_PAYMENT_PENDING`, `CART_ALREADY_ORDERED`, nhánh `OpenCheckoutPort` của job dọn giỏ, TD-21. Bên nhận `cart-cleanup` (làm A-1 trước). Phía web: `cart-revision`, lần đọc lại giỏ "đoán giờ" ở `OrderConfirmation` |
| Giữ | BD-10, BD-11, BD-14 (thử lại thẻ trên cùng PaymentIntent), `expectedTotal`, `Idempotency-Key`, outbox cho email và `sales-count` |
| Docs phải sửa | 02: bỏ BD-09; BD-14 bỏ câu "đặt lại từ giỏ"; BD-15 thêm ngoại lệ đơn chưa trả; FR-CHK-04. 03, 05 (ràng buộc bỏ), 06 (mã lỗi bỏ và mới). ADR mới thay một phần M3 D-6 và M6 D-1. m6-plan: tiêu chí "kill -9 xong giỏ vẫn được dọn" thành "giỏ đổi cùng commit với đơn"; tiêu chí "sự kiện tới hai lần chỉ gây một lần dọn giỏ" chuyển sang `sales-count` |
| Thứ tự | Gộp EVT-02 trước, vì REV-07b sửa đúng các bên nhận mà EVT-02 vừa chuyển sang RabbitMQ |

## 3. Lỗi luồng người dùng

### U-1. Đặt ra đơn khác với đơn khách đã nhìn thấy (nặng nhất)

- **Kịch bản (P4)**: tab B ở bước 3, tóm tắt ghi *Aero Runner · Size 42 · 930.000 ₫*. Tab A xóa size 42, thêm size 43 1/3 cùng giá. Tab B bấm Đặt hàng: tóm tắt vẫn ghi size 42, đơn trong DB là **size 43 1/3**.
- **Vì sao**: đặt đơn chỉ so `expectedTotal`. Báo giá đã có `cartVersion` nhưng request không gửi lại. Tổng tiền là một con số đại diện cho giỏ; đổi món mà không đổi giá thì nó không đổi (B-3 khác B-5).
- **Vì sao test không bắt**: `CheckoutConcurrencyIT` chỉ thử hai tab đặt **cùng một** giỏ; không test nào đổi giỏ mà giữ nguyên tổng.
- **Sửa**: `expectedCartVersion` trong body, lệch thì 409 `CART_CHANGED`; web tải lại tóm tắt ngay tại bước 3, hiện "Giỏ hàng vừa thay đổi, hãy xem lại". Body đổi theo giỏ nên dấu vân tay của `Idempotency-Key` tự đổi: bỏ được `cart-revision` (T-1). `PRICE_CHANGED` giữ riêng (B-5); web xử lý hai mã giống nhau.
- **Vì sao trong body, không phải `If-Match`**: cùng một cơ chế (điều kiện theo phiên bản), chỉ khác chỗ đặt. (1) Theo RFC 9110, `If-Match` so với tài nguyên đích của request; đích của `POST /checkout/orders` là tập đơn hàng, không phải giỏ. (2) `IdempotencyFilter` chỉ băm body: phiên bản nằm ở header thì bấm lại cùng key sau khi giỏ đổi sẽ nhận lại đơn cũ thay vì bị từ chối, và web lại phải giữ `cart-revision`.
- **Ước lượng**: 3 SP.

### U-2. Đặt xong bấm Back thì hiện lại bước 3 cũ

- **Kịch bản (P2)**: đặt COD xong, bấm Back: về `/checkout?step=3` với địa chỉ và tóm tắt cũ ("SL 2 · 1.800.000 ₫"), trong khi giỏ trên server đã trống. Chưa thử bấm Đặt hàng lúc đó; theo code thì sẽ nhận `CART_EMPTY` và bị đưa về `/cart`.
- **Vì sao**: Next giữ trang cũ khi đi Back; báo giá lấy từ cache (T-8).
- **Sửa**: trang checkout hiện lại thì đọc lại báo giá; giỏ trống thì hiện màn "Giỏ trống" có sẵn, kèm link tới đơn vừa đặt.
- **Ước lượng**: 1 SP.

### U-3. Các tab không báo cho nhau khi giỏ đổi

- **Kịch bản (P5)**: hai tab ở `/cart`, tab A đổi số lượng 1 → 3. Tab B vẫn hiện 1, kể cả khi đưa lên trước.
- **Sửa**: phát "giỏ đã đổi" qua `BroadcastChannel` (phần phiên đăng nhập đã làm đúng kiểu này); tab nhận được thì đọc lại giỏ và báo giá. Kèm T-8.
- **Ước lượng**: 1 SP.

### U-4. Tải lại trang checkout là mất hết

- **Kịch bản (P6)**: tải lại ở bước 3 thì về bước 1, mọi ô trống.
- **Sửa**: theo Q-3.
- **Ước lượng**: 2 SP.

### U-5. Không có trang lỗi

- **Kịch bản (code)**: không có `error.tsx` hay `global-error.tsx`. `getProduct`, `searchProducts`, `getCategoryTree` ném lỗi thẳng ra ngoài, nên backend lỗi lúc render ở server thì khách thấy trang lỗi mặc định tiếng Anh của Next. Header cũng đọc danh mục từ server.
- **Sửa**: `error.tsx` cho `(shop)` và `admin`, `global-error.tsx` ở gốc; câu tiếng Việt, nút thử lại. Làm chung WEB-18 được.
- **Ước lượng**: 1 SP.

### U-6. Nhân viên không tìm được đơn

- **Kịch bản (code)**: `GET /admin/orders` chỉ lọc theo trạng thái và ngày.
- **Sửa**: tìm theo mã đơn (khớp đúng), email, số điện thoại. Đo `EXPLAIN (ANALYZE, BUFFERS)` trước khi thêm index.
- **Ước lượng**: 3 SP.

### U-7. Đơn "Đã hủy" mà khách không hủy; thẻ bị từ chối không có đường sang COD

- **Kịch bản (P3)**: thành viên đặt thẻ, quay lại giỏ, đặt lại bằng COD. Lịch sử đơn có `…000004 Đã xác nhận` và `…000003 Đã hủy`. Nhân viên đọc lý do `superseded by a new order`. Trang nhập thẻ không có nút đổi cách trả.
- **Sửa**: Q-1, §2.1. Không còn đơn bị thay; đơn chưa trả có nút "Đổi cách thanh toán".
- **Ước lượng**: tính trong REV-07b (§7).

### U-8. Câu chữ hứa điều không làm được, hoặc nói bằng ngôn ngữ của code

- Trang sản phẩm ghi "Tự hủy được khi đơn chưa được chuẩn bị"; khách vãng lai không tự hủy được (sau §2.1: chỉ hủy được đơn chưa trả).
- "Hãy liên hệ cửa hàng" mà cả site không có chỗ liên hệ: thêm hotline hoặc email (giả) ở footer.
- Trang xác nhận ghi "Thông tin đơn hàng gửi tới …" khi email thật chưa có (M6).
- Câu báo nhắc "tab khác". Các mã bị gỡ ở §2.1 thì bỏ luôn câu; mã còn lại nói theo việc khách phải làm tiếp.
- Với đơn thẻ, nút ghi "Đặt hàng" nhưng bấm xong còn một trang trả tiền: ghi "Tiếp tục tới thanh toán".
- **Ước lượng**: 1 SP.

### U-9. Khách vãng lai không được mời đăng nhập ở checkout

- Thành viên được miễn phí giao hàng 30.000 ₫ nhưng bước 1 không có link đăng nhập. Thêm "Đăng nhập để được miễn phí giao hàng", đăng nhập xong quay về `/checkout`.
- **Ước lượng**: 1 SP.

### U-10. Bước 2 chỉ có một lựa chọn

- Chỉ có `STANDARD`, đã chọn sẵn. Gộp đi, 3 bước còn 2; sửa luôn helper E2E `placeOrder`.
- **Ước lượng**: 1 SP.

### U-11. Địa chỉ theo mẫu 3 cấp đã cũ

- Từ 01/07/2025 Việt Nam bỏ cấp huyện, còn tỉnh và xã/phường. Bắt buộc phường/xã, ẩn Quận/Huyện; cột `district` giữ cho đơn cũ, không cần migration.
- **Ước lượng**: 2 SP.

### U-12. Phí giao hàng ghi cứng ở 5 chỗ phía web (B-18)

- Dải thông báo, footer, trang sản phẩm, gợi ý ở bước giao hàng, `FREE_SHIPPING_FROM` trong [cart-summary.tsx](../../frontend/src/features/cart/components/cart-summary.tsx); backend đọc `SHIPPING_FLAT_FEE`, `SHIPPING_FREE_THRESHOLD`. API trả hai số này.
- **Ước lượng**: 2 SP.

### U-13. Đổi màu thì mất size đã chọn

- `PurchasePanel` có `key={colorway.code}` nên state bị xóa khi đổi màu. Giữ size nếu màu mới còn size đó.
- **Ước lượng**: 1 SP.

### U-14. Ô số lượng luôn cho chọn 1–5

- Chọn xong mới báo "không đủ hàng". Theo Q-4.
- **Ước lượng**: 2 SP.

### U-15. Hai test E2E chập chờn

- [account.spec.ts:146-147](../../e2e/tests/account.spec.ts) và 212-213 bấm "Tiếp tục" hai lần liền. `next()` là async (chờ kiểm form) nên lần bấm thứ hai rơi vào lúc vẫn ở bước 1, chuyển 1 → 2 lần nữa; test chờ bước 3 mãi. Đỏ ở máy dev ngày 2026-12-18. Dùng helper `placeOrder`, vì helper đó có chờ.
- **Ước lượng**: 0,5 SP, làm cùng U-10.

## 4. Kỹ thuật

### 4.1. Cơ chế sinh ra để vá cơ chế khác

| # | Hiện tại | Vá cho cái gì | Sau khi sửa |
|---|---|---|---|
| T-1 | `cart-revision`: mã ngẫu nhiên trong localStorage, đổi mỗi lần sửa giỏ, ghép vào dấu vân tay của `Idempotency-Key`; rải ở 6 file web | Request đặt đơn không mang phiên bản giỏ (B-3) | Bỏ, nhờ U-1 |
| T-2 | Bộ máy thay đơn cũ: gọi Stripe cho từng đơn cũ trước khi đặt (đặt lại phải chờ một vòng mạng), khóa kho cho hàng của đơn cũ, `supersede`, hai ràng buộc, bốn mã lỗi, nhánh `OpenCheckoutPort`, TD-21, index ở [perf/superseded-order-lookup.md](../perf/superseded-order-lookup.md) | Hàng còn trong giỏ khi đơn thẻ chờ trả | Gỡ cả cụm (§2.1) |
| T-3 | Dọn giỏ bất đồng bộ; web đọc lại giỏ ngay sau 201 (thường chưa dọn xong) và một lần ở trang xác nhận. Đo được: mini-cart hiện số cũ dưới 0,5 giây sau đơn COD (P2) | Tách dọn giỏ khỏi đơn để lỗi sửa giỏ không làm hỏng đơn (TD-10, TD-16) | Dọn trong transaction (Q-2); web chỉ đọc lại sau 201, không phải đoán |
| T-4 | "Thêm vào giỏ": cộng số trước, trừ lại khi lỗi, đếm số lượt đang chạy để chỉ lượt cuối đọc lại giỏ (REV-03). TD-22 vẫn còn | Response về lẫn thứ tự; lượt đầu chưa có cookie giỏ | `scope: { id: 'cart' }` của TanStack Query (có trong bản 5.108 đang dùng): các lượt chạy lần lượt, xong TD-22, bỏ phần đếm. Giữ optimistic (B-13) |

### 4.2. Đặt sai chỗ

| # | Hiện tại | Vì sao không ổn | Sửa |
|---|---|---|---|
| T-5 | Lý do hủy do hệ thống ghi là chữ tiếng Anh (`"reservation expired"`, `"cancelled by customer"`, `"superseded by a new order"`) trong `order_status_history.note`, ~~hiện thẳng cho nhân viên~~ | Không dịch, không lọc, không thống kê được; lệch BD-09 | Q-5. **Sửa khi làm**: trang nhân viên không hiện ghi chú do hệ thống ghi, chỉ hiện người làm; nên chỉ cần hiện "Khách tự hủy" cho lượt hủy của khách. `superseded by a new order` hết cùng BD-09. Đổi ghi chú sang mã để dành tới khi có báo cáo lý do hủy |
| T-6 | Mức tồn kho đi giữa các module bằng `String` (`"OUT"`, `"SHORT"`, `"IN_STOCK"`); `AddCartItemService` so `OUT.equals(...)` | Viết sai một chữ là lỗi lúc chạy, compiler không bắt | Enum ở `inventory.application.dto`, lớp mà module khác được phép dùng |
| T-7 | Phí giao hàng: hai nguồn sự thật | Sớm muộn lệch nhau | U-12 |
| T-8 | `staleTime` 30 giây cho mọi query ([providers.tsx](../../frontend/src/app/providers.tsx)); giỏ và báo giá không ghi đè, còn danh sách đơn đặt 0 | Ngược với độ "dễ đổi": giỏ đổi nhiều nhất, dùng chung giữa các tab, mà lại được coi là "còn mới" lâu nhất. Một nửa nguyên nhân của P4, P5 | Giỏ và báo giá `staleTime: 0`, cộng U-3 |
| T-9 | Lịch sử đơn lấy mọi đơn, không lọc | Hiện đang hiện đơn bị thay | Sau Q-1 không còn đơn bị thay. Đơn thẻ hết hạn vẫn hiện: đó là một việc mua có thật, chưa xong. Không cần lọc |

### 4.3. Thiết kế cho tương lai

| # | Hiện tại | Đánh giá |
|---|---|---|
| T-10 | `PaymentAttempt`: mỗi thanh toán có nhiều lần thử, làm sẵn cho cổng QR (mã hết hạn thì tạo mã mới, TD-12) | Với Stripe, gần như mỗi đơn một lần thử (BD-14 thử lại trên cùng PaymentIntent). Không gây lỗi, có test giữ đúng, gỡ thì tốn. **Giữ, không xây thêm** cho tới khi có cổng thứ hai |

### 4.4. Bất đồng bộ, transaction, outbox, RabbitMQ

| # | Vấn đề | Kịch bản | Sửa | Khi nào |
|---|---|---|---|---|
| A-1 | **Bỏ một bên nhận thì queue và binding của nó ở lại trên RabbitMQ.** `EventTopology` chỉ khai báo, không xóa | REV-07b bỏ `cart-cleanup`: mỗi đơn thêm một tin vào `events.cart-cleanup` không ai đọc, chồng mãi; `events.failed` không đếm được vì không ai nhận | Danh sách "bên nhận đã bỏ", `RabbitAdmin` xóa queue và binding lúc khởi động. Test: bỏ bên nhận, khởi động lại, queue mất | REV-07b, **trước** khi bỏ `cart-cleanup` |
| A-2 | **Bên nhận chạy trong transaction DB** (`EventDelivery`, `REQUIRES_NEW`). Đúng cho việc ghi DB; sai cho SMTP ở EMAIL-01: giữ kết nối DB trong lúc chờ máy chủ mail (B-11). Thêm nữa `SendOrderConfirmationService` đọc lại đơn **lúc giao**, ngược với M6 D-5 | SMTP chậm 10 giây, 10 email cùng lúc: hết pool 10 kết nối, khách không đặt được đơn. Tin thử lại sau 30 phút cho đơn đã hủy vẫn gửi "xác nhận" | Kiểu bên nhận "việc bên ngoài": gửi ngoài transaction, xong mới ghi dấu bằng transaction ngắn (vẫn ít nhất một lần, như D-4). Email dựng từ dữ liệu trong sự kiện | Trong EMAIL-01 |
| A-3 | **Sự kiện không có luật tương thích** (B-19). Bên nhận đọc JSON vào record của bản đang chạy | Bỏ hoặc đổi tên một trường: tin còn trong queue, phòng chờ, queue lỗi lúc deploy đọc ra `null`, hỏng 5 lần | Ghi vào ADR-0014: chỉ được **thêm** trường; đổi nghĩa thì làm loại sự kiện mới, giữ bên nhận loại cũ thêm một bản phát hành | REV-07b |
| A-4 | **Vòng lặp nóng.** Không chuyển được tin lỗi sang phòng chờ hay queue lỗi bằng một lỗi không phải `AmqpException` (ví dụ `UnroutableEventException` vì phòng chờ bị xóa) thì lỗi bay ra listener; Spring AMQP mặc định trả tin về queue ngay | Tin lỗi quay vòng hàng nghìn lần mỗi giây, mỗi vòng một transaction | Queue chính có dead-letter sang queue `.failed`, `default-requeue-rejected: false`: broker tự đỡ khi code không chuyển được tin | REV-07a |
| A-5 | **Dấu chống lặp chỉ giữ 7 ngày**, mà một tin có thể có hai bản (gửi bản sao sang phòng chờ rồi mới ack bản gốc; app chết giữa hai bước) và bản kia nằm trong queue lỗi lâu hơn | Chạy lại tin cũ sau 8 ngày: `sales-count` cộng hai lần | Giữ `processed_event` 30 ngày; runbook ghi "không chạy lại tin quá 30 ngày" | REV-07a |
| A-6 | **Quên mật khẩu lộ email có tài khoản qua thời gian trả lời**: có tài khoản thì sinh token, ghi DB rồi mới trả lời; không có thì trả lời ngay. Chú thích trong code nói hai đường "về gần như cùng lúc" | Đo nhiều lần đoán được email nào có tài khoản; chênh vài mili giây, khó khai thác qua mạng thật | Đưa phần ghi DB sang thread nền; chặn tần suất ở M7 | M7 |
| A-7 | Đã biết: gọi Stripe không có hạn tổng (TD-15); job hoàn tiền không lùi, không dừng (TD-23) | | PAY-01 | M6 |

### 4.5. Thiếu test

| Thiếu | Hậu quả | Thêm |
|---|---|---|
| Giỏ đổi mà tổng giữ nguyên lúc đặt đơn | U-1 lọt qua | IT ở `PlaceOrderIT`; E2E từ P4 |
| Hai tab đặt cùng giỏ khi chỉ còn khóa lạc quan của giỏ | Bỏ `uk_orders_cart_version` mà không chứng minh được còn chặn | Sửa `CheckoutConcurrencyIT` (8 tab một giỏ): đúng một đơn, còn lại `CART_CHANGED` |
| Hàng về giỏ khi đơn chưa trả kết thúc | B-7 mới | IT cho hủy và hết hạn; E2E "Đổi cách thanh toán" |
| Mini-cart sau đơn thẻ được trả | Chỉ P1 kiểm bằng tay | Một dòng trong E2E-04 |
| Bấm "Tiếp tục" không chờ (U-15) | Đỏ ở máy chậm | Dùng `placeOrder` |

## 5. Đã soát, đúng

| Phần | Kết quả |
|---|---|
| Đăng nhập, `?next=` | `safeNext` chỉ nhận đường dẫn trong shop, chặn vòng lặp về trang đăng nhập |
| Phiên giữa các tab (B-15) | `navigator.locks` xếp hàng đổi token **và** đăng nhập, đăng xuất, để kết quả đổi token của phiên cũ không về sau và ghi đè cookie của phiên mới; `RACED` ở server đỡ trình duyệt không có khóa (HTTP thường). Hai lớp, hai bài toán. Đăng xuất ở tab kia thì tải lại; đăng nhập thì không, form đang gõ còn nguyên |
| Gộp giỏ khi đăng nhập | Báo đôi bị cắt bớt; gộp lỗi vẫn đăng nhập được |
| Danh sách, bộ lọc | URL là nguồn sự thật, Back về đúng bộ lọc trước, bản nháp riêng trên mobile |
| `search` | Không có bảng riêng phải đồng bộ: đọc thẳng `catalog`, `inventory` bằng SQL viết tay, giá trị đều là tham số, thứ tự kết thúc bằng `c.id` nên phân trang không nhảy |
| Đặt đơn khi mạng chập chờn (B-2) | Không ra đơn thứ hai; `IdempotencyFilter` giành khóa bằng `ON CONFLICT`, so băm body, 5xx thì bỏ khóa, lần gửi lại nhận lại cả cookie |
| Trả thẻ | 3-D Secure, thẻ bị từ chối, PaymentIntent bị hủy (E2E-04) |
| Hủy đơn | Hỏi lại, nói rõ tiền và hàng đi đâu; mọi lời gọi cổng ở ngoài transaction (`CancelOrderService`, `TransitionOrderService`, webhook, job hết hạn, mở lần thử) |
| Outbox (B-8) | Ghi cùng transaction (`MANDATORY`); chỉ đánh dấu đã gửi sau khi broker xác nhận (publisher confirm, `mandatory`, `publisher-returns`); `FOR UPDATE SKIP LOCKED` có index một phần; dấu `processed_event` commit cùng việc của bên nhận; `REQUIRES_NEW` an toàn vì thread listener không có transaction ngoài; `requestId` theo sang việc nền |
| Thanh toán → đơn | `PaymentSucceededEvent → PAID` đồng bộ, cùng transaction (B-10) |
| Email quên mật khẩu | Gửi sau khi token đã commit, trên thread riêng |
| Kho (B-1) | `CHECK (on_hand - reserved >= 0)` ở DB |
| Upload ảnh | Presign ký kích thước; lúc gắn ảnh chỉ hỏi kho ảnh của mình theo tên đã kiểm, kiểm magic bytes, tối đa 5 MB |
| Admin sửa sản phẩm (B-14) | Báo ai vừa sửa; `refreshShop` xóa cache theo tag |
| Token `order_access` trong bảng idempotency | Câu trả lời lưu cho lần gửi lặp chứa `Set-Cookie` với token thô suốt 24 giờ, trong khi bảng đơn chỉ lưu bản băm. Nhưng server khóa token sau `GUEST_ACCESS_WINDOW` (1 giờ), và ai đọc được DB thì vốn đọc thẳng được địa chỉ trong `ordering.orders`. Không mở thêm được gì: **ghi nhận, không sửa** |

**Bộ E2E**: 16 đạt, 2 hỏng; hai test hỏng là lỗi của chính test (U-15), không phải lỗi app hay lỗi do EVT-02.

**Chưa soát kỹ, có lý do**: `devseed` (công cụ sinh dữ liệu cho máy dev); từng component admin (chỉ soát theo luồng); cấu hình bảo mật CORS, cookie, `Origin` (đã soát ở [review M4](2026-12-15-m4.md)); hiệu năng (đã đo bằng k6, [perf/staging-k6.md](../perf/staging-k6.md)).

## 6. Kết luận đã bị bác bỏ

Ghi lại để không lặp lại cùng một suy đoán:

| Đã nghĩ | Thực tế |
|---|---|
| Đơn thẻ trả xong thì giỏ không về 0 | P1: về 0 ngay lần đọc đầu. Lời phàn nàn "giỏ không clear" cần thêm thông tin: môi trường nào, cách trả nào. Sau Q-2 thì câu hỏi này mất |
| Đơn COD: giỏ có thể không về 0 | P2: số cũ hiện dưới 0,5 giây rồi tự về 0 |
| Bấm đúp "Thêm vào giỏ" thì thêm 2 đôi | P7: khách vãng lai được 1 đôi (lần thứ hai rơi vào TD-22). Chưa thử với thành viên |
| Đăng nhập ở tab khác làm mất form checkout | Chỉ đăng xuất mới tải lại |
| `CONCURRENT_MODIFICATION` khi sửa giỏ hay gặp | Hiếm: trong một tab, các lần sửa giỏ đã đi lần lượt |
| Không cần `ETag`/`If-Match` | Cái U-1 thiếu chính là điều kiện theo phiên bản mà `If-Match` đại diện; chỉ có chỗ đặt (body) là khác, vì lý do ở U-1 |
| Hai lớp chống đua khi đổi token là dư | Hai lớp giải hai bài toán (§5) |
| Token thô trong bảng idempotency là lỗi bảo mật cần sửa | Token hết hạn sau 1 giờ; ai đọc được DB thì đã đọc được thứ token bảo vệ (§5) |
| Hàng về giỏ khi đơn chưa trả kết thúc thì chạy qua outbox | Khách bấm "Đổi cách thanh toán" là đang chờ checkout có hàng: chạy bất đồng bộ lặp lại đúng lỗi T-3 (§2.1) |
| Giữ `uk_orders_cart_version` cạnh `expectedCartVersion` | Khóa lạc quan của giỏ trong transaction đặt đơn đã chặn hai tab; ràng buộc kia là cơ chế thứ hai cho cùng bài toán (B-4) |

## 7. Kế hoạch sửa

Velocity khoảng 16 SP mỗi sprint. REV-07 cộng lại khoảng 27 SP, gần hai sprint: thêm REV-07 vào m6-plan và dời việc của Sprint 22–24 (đề xuất cắt theo thứ tự đã ghi ở m6-plan: Lighthouse WEB-18 → WISH-01).

| Gói | Mục | SP | Khi nào |
|---|---|---|---|
| **REV-07a**: lỗi thật, không đụng tới các quyết định ở §2 | U-1 + T-1 (`expectedCartVersion`, bỏ `cart-revision`), U-2, U-3 + T-8, U-5, U-8 (trừ câu của các mã bị gỡ ở 07b), T-4, A-4, A-5, U-15, test ở §4.5 dòng 1, 4, 5 | ~12 | Ngay sau khi gộp EVT-02 |
| **REV-07b**: theo §2.1 | A-1 (**làm đầu tiên**), A-3, Q-1 + Q-2 (trừ hàng trong transaction, gỡ cả cụm B-4, migration bỏ hai ràng buộc), B-7 (hàng về giỏ, "Đổi cách thanh toán", vãng lai hủy đơn chưa trả), T-5 (Q-5), U-4 (Q-3), ADR mới, docs 02/03/05/06, test ở §4.5 dòng 2, 3 | ~15 | Sau 07a, trước EMAIL-01 |
| **Trong EMAIL-01** | A-2 | ~2 | Khi làm EMAIL-01 |
| **Backlog** | U-6 (nên sớm, nhân viên dùng hằng ngày), U-9, U-10, U-11, U-12 + T-7, U-13, U-14 (Q-4), T-6; A-6 sang M7 | ~13 | Sprint 24 hoặc M6b |

Mỗi gói theo [quy trình story](../../CLAUDE.md): nhánh `fix/…` từ `main`, test cho mã lỗi mới (`CART_CHANGED`) và cho từng mã bị gỡ, cập nhật CHANGELOG, m6-plan, ma trận truy vết ở 02. Bản thăm dò P1–P7 (giữ ngoài repo) làm điểm bắt đầu cho E2E mới.

## 8. Bài học

- **Mỗi bài toán một cơ chế.** Hai cơ chế cho cùng một bài toán (B-4 có ba) là dấu hiệu một trong số đó đang vá cho một quyết định sai ở chỗ khác. Tìm quyết định đó trước khi thêm cơ chế thứ ba.
- **Một con số đại diện không thay được thứ nó đại diện** (U-1): tổng tiền chỉ đúng khi mọi thay đổi của giỏ đều làm đổi tổng. Muốn kiểm thứ gì thì gửi chính phiên bản của thứ đó.
- **Việc là một phần kết quả của thao tác thì làm cùng transaction; việc không ai đứng chờ mới đưa ra ngoài** (B-6, B-7, B-8). Câu hỏi để phân loại: "ngay sau khi bấm, khách có nhìn thấy kết quả của việc này không?"
- **Cơ chế được chọn để học thì ghi rõ là để học** (Q-6), và vẫn phải dùng cho đúng (A-1, A-4).
- **Lỗi đúng nhưng nói bằng ngôn ngữ của code vẫn là lỗi trải nghiệm**: "tab khác", lý do hủy tiếng Anh, đơn "Đã hủy" mà khách không hủy.
- **Cache theo độ "dễ đổi" của dữ liệu, không một mức cho cả app** (T-8).
- **Đánh giá rủi ro theo thứ kẻ tấn công thật sự có thêm** (§5, token trong bảng idempotency): một bí mật chỉ đáng bảo vệ khi lộ nó cho thêm quyền mà kẻ lộ chưa có sẵn.
- **Đo trước khi kết luận** (§6): nhiều suy đoán về đua thời gian và về thao tác bấm sai khi chạy thật.
