# ADR-0016: Hàng rời giỏ ngay lúc đặt đơn, trong cùng transaction; giỏ có một cơ chế chống đặt trùng

- Trạng thái: Accepted (2026-12-18, REV-07)
- Ngày: 2026-12-18
- Liên quan: [review 2026-12-18](../reviews/2026-12-18-flow-and-tech.md) (Q-1, Q-2, B-3, B-4, B-6, B-7, U-1, U-7), BD-09 (bỏ), BD-12, BD-14, BD-15, M3 plan D-6 (thay một phần), M6 plan D-1 (thay một phần), TD-21, [ADR-0014](0014-transactional-outbox.md), [ADR-0015](0015-rabbitmq-after-outbox.md)

## Bối cảnh

- Từ M3 (D-6), đơn thẻ chờ trả thì hàng **vẫn nằm trong giỏ**; giỏ chỉ được dọn khi đơn chắc chắn, sau commit, qua outbox (M6 D-1).
- Hàng còn trong giỏ nên khách đặt lại được từ cùng giỏ đó. Để không giữ hàng hai lần, phải có BD-09: đơn mới thay đơn cũ, cùng `uk_orders_pending_cart`, bốn mã lỗi (`CHECKOUT_IN_PROGRESS`, `PREVIOUS_ORDER_PAID`, `PREVIOUS_ORDER_PAYMENT_PENDING`, `CART_ALREADY_ORDERED`), một lần gọi cổng thanh toán trước mỗi lần đặt lại, và TD-21. Khách thấy một đơn "Đã hủy" mà họ không hủy (review U-7).
- Hai tab đặt cùng một giỏ có tới ba cơ chế chặn (`uk_orders_cart_version`, `uk_orders_pending_cart`, BD-09). Trong khi đó, chuyện "đơn đúng là giỏ khách đang nhìn" lại không có cơ chế nào: đặt đơn chỉ so tổng tiền, nên tab khác đổi size cùng giá thì đơn ra size khác với thứ khách thấy (U-1, đã tái hiện bằng E2E).
- Dọn giỏ bất đồng bộ nên web phải đoán lúc nào việc dọn xong; mini-cart hiện số cũ ngay sau khi đặt (P2).

## Các lựa chọn đã cân nhắc

1. **Giữ M3 D-6, vá phần hiển thị**: thêm dải báo "đơn đang chờ thanh toán", ẩn đơn bị thay. Ít việc, nhưng mọi cơ chế ở trên vẫn còn, và U-1 vẫn cần một cơ chế mới.
2. **Hàng rời giỏ lúc đặt đơn, cho cả COD lẫn thẻ, cùng transaction; đơn chưa trả kết thúc thì hàng về giỏ, cũng cùng transaction**. Giỏ là "đang định mua", đơn là "đã chốt mua". Đây cũng là cách các sàn mà khách Việt Nam quen dùng.
3. **Nhập thẻ ngay trong checkout, chỉ tạo đơn khi khách bấm trả** (Stripe deferred intent): gần như không còn đơn treo, nhưng phải đổi cả luồng WEB-11 và module `payment`. Để sau, nếu cần.

## Quyết định

Chọn **2**.

- Đặt đơn (`PlaceOrderService`, một transaction): đọc giỏ; so `expectedCartVersion` với phiên bản vừa đọc (409 `CART_CHANGED`); so `expectedTotal` (BD-12, vẫn cần vì giỏ không lưu giá, BD-08); khóa kho; giữ hàng; lưu đơn; **trừ đúng số đã đặt khỏi giỏ**. Entity giỏ đọc lúc báo giá vẫn được JPA quản lý trong transaction đó, nên `@Version` khi lưu giỏ so với đúng phiên bản đã đọc: tab khác vừa sửa hay vừa đặt chính giỏ này thì lần lưu hỏng, cả đơn rollback, khách nhận `CART_CHANGED`.
- **Một cơ chế** cho cả hai bài toán "đúng giỏ đang nhìn" và "hai tab không đặt trùng": phiên bản của giỏ. Bỏ `uk_orders_pending_cart`, `uk_orders_cart_version` và cột `orders.cart_version` (V30).
- Đơn **chưa từng trả tiền** mà kết thúc (`EXPIRED`, hoặc hủy từ `PENDING_PAYMENT`) thì hàng về lại giỏ, trong cùng transaction đóng đơn (`PendingOrderCloser`), tối đa 5 mỗi size. Không qua outbox: khách bấm "Đổi cách thanh toán" thì checkout mở ngay sau đó phải đã có hàng. Đơn COD, hoặc đơn đã trả rồi hủy, không trả hàng về giỏ.
- Đơn chưa trả có "Đổi cách thanh toán" và "Hủy" (`POST /checkout/orders/{n}/cancel`), dùng được cả với cookie `order_access` của khách vãng lai: đơn chưa trả thì không có tiền phải hoàn, và token là bí mật, không đoán được như mã đơn cộng email (lý do của BD-15).
- Outbox chỉ còn cho đúng phản ứng phụ không ai đứng chờ: email, đếm số đã bán. Bên nhận `cart-cleanup` bị bỏ; queue của nó được xóa khi app nối broker (`RetiredQueues`).
- Quy tắc phân loại cho lần sau: **ngay sau khi bấm, khách có nhìn thấy kết quả của việc này không?** Có thì làm cùng transaction; không thì đưa ra outbox.

## Hệ quả

- (+) Gỡ BD-09, bốn mã lỗi, hai ràng buộc DB, một lần gọi cổng mỗi lần đặt lại, TD-21, `cart-revision` phía web. Giỏ đúng ngay sau khi đặt, không phải đoán.
- (+) `CheckoutConcurrencyIT`: 8 tab cùng đặt một giỏ (COD hay thẻ) ra đúng một đơn, chỉ nhờ khóa lạc quan của giỏ.
- (−) Đơn thẻ bỏ dở vẫn hiện trong lịch sử, là "Hết hạn thanh toán" hoặc "Đã hủy". Đó là một việc mua có thật; hàng đã về giỏ.
- (−) Khách vãng lai đã đăng nhập (giỏ khách gộp vào tài khoản) rồi để đơn thẻ cũ hết hạn: `cart_id` của đơn trỏ tới giỏ đã gộp, hàng không về đâu. Hiếm; khách thêm lại được. **Đã sửa ở REV-08**: `cart.merged_cart` nhớ giỏ khách gộp vào tài khoản nào, hàng về giỏ tài khoản.
- (−) Đóng đơn giờ ghi cả dòng giỏ: giỏ bị sửa đúng lúc đó thì lần đóng rollback, job hết hạn thử lại sau 5 phút (giữ hàng thêm 5 phút).
- Xem lại nếu chuyển sang lựa chọn 3, hoặc nếu có cổng thanh toán không hủy được yêu cầu (VietQR, TD-12): khi đó "hết hạn" không có nghĩa là tiền không thể về.
