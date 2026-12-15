# ADR-0013: Hoàn tiền khi hủy đơn: ghi nợ hoàn cùng transaction hủy, gọi cổng sau commit, job thử lại

- Trạng thái: Accepted (2026-12-15, ORD-09)
- Ngày: 2026-12-15
- Liên quan: FR-ORD-06, BD-11, BD-16, M4 plan D-8 và D-9, ORD-09, [ADR-0010](0010-late-payment.md), [ADR-0012](0012-payment-module.md), G4.06 (transaction), G4.12 (idempotency)

## Bối cảnh

- Member hủy được đơn `PAID` (FR-ORD-06). Khi hủy thì đơn chuyển `CANCELLED`, hàng về kho, và **tiền phải được hoàn đúng một lần**.
- Đơn và kho nằm trong DB của mình. Tiền thì nằm ở Stripe: chỉ thay đổi được qua lời gọi mạng, và lời gọi đó có thể lỗi, chậm, hoặc thành công mà mình không nhận được câu trả lời.
- Không có transaction nào bao được cả DB lẫn Stripe:
  - Gọi Stripe **trong** transaction: nếu transaction rollback sau đó (lỗi optimistic lock, kho lệch), tiền đã hoàn mà đơn chưa hủy. Trong lúc chờ mạng, transaction còn giữ connection và khóa dòng, đúng kiểu lỗi đã làm treo pool ở REV-03.
  - Gọi Stripe **trước** transaction: Stripe lỗi thì không hủy được đơn, khách phải bấm lại.
  - Gọi Stripe **sau** commit, mà không ghi lại gì: server tắt hoặc Stripe lỗi đúng lúc đó thì đơn đã hủy mà không ai biết còn nợ khách tiền.
- Stripe chặn hoàn hai lần bằng idempotency key. Từ ADR-0010, `StripePaymentProvider.refund` đã dùng key `refund-<PaymentIntent>`, và lần thử (`payment_attempt`) có trạng thái `REFUNDED`.
- Module `payment` đã có ShedLock và mẫu job chạy mỗi phút (job hết hạn, ORD-07).

## Các lựa chọn đã cân nhắc

1. **Gọi Stripe trong transaction hủy**: viết đơn giản nhất. Bị loại vì hai lý do ở trên: tiền hoàn mà đơn không hủy, và giữ connection trong lúc chờ mạng.
2. **Hủy trước, hoàn sau commit, không ghi lại**: Stripe lỗi thì mất dấu khoản nợ. Phải dò log để biết ai chưa được hoàn.
3. **Outbox chung (bảng sự kiện + worker)**: đúng về lý thuyết (G9.05), nhưng outbox là việc của M6. Làm riêng cho một luồng thì tạo ra hạ tầng mới mà chỉ một chỗ dùng.
4. **Ghi nợ hoàn trong transaction hủy, gọi cổng sau commit, job thử lại**: một cột `payment.refund_requested_at` đóng vai một "outbox" chỉ dành cho hoàn tiền.

## Quyết định

Chọn (4).

- **Một transaction** (`OrderCanceller`): đọc lại đơn → `Order.cancel` → lưu đơn (flush ngay) → nhập lại kho (lượt giữ `COMMITTED → RETURNED`, `RESTOCK` trong sổ kho, D-9) → `payment.requestRefund` ghi `refund_requested_at`. Bước nào lỗi thì cả bốn cùng rollback.
- Lưu đơn là bước ghi **đầu tiên**. Từ lúc đó dòng `orders` bị khóa: lần hủy thứ hai, hoặc nhân viên chuyển đơn sang xử lý, phải chờ ở dòng này rồi lỗi optimistic lock (409). Bên thua dừng lại trước khi đụng tới kho hay tiền.
- **Sau commit** (`CancelOrderService`, không có `@Transactional`): gọi `RefundPaymentUseCase` → Stripe hoàn tiền với key `refund-<PaymentIntent>` → ghi lần thử `REFUNDED`, thanh toán `REFUNDED` trong một transaction ngắn. Nếu lỗi thì chỉ ghi log, API vẫn trả đơn đã hủy với `refundStatus: PENDING`.
- **Job `refund-retry`** chạy mỗi phút (ShedLock), tìm thanh toán `PAID` có `refund_requested_at` (index một phần `ix_payment_refund_pending`, [perf/refund-retry.md](../perf/refund-retry.md)) rồi gọi lại cùng use case. Một khoản lỗi không chặn các khoản khác.
- **Hoàn đúng một lần** nhờ ba lớp: transaction hủy chỉ thành công một lần (khóa dòng đơn + `@Version`); lần thử đã `REFUNDED` thì không gọi cổng nữa; lần gọi ngay sau commit và job có chạy chồng nhau thì Stripe vẫn trả lại cùng một khoản hoàn nhờ idempotency key.
- Đơn `PENDING_PAYMENT`: hỏi cổng trước như ADR-0010 (`SettlePaymentUseCase`, ngoài transaction). Tiền không thể về thì đóng thanh toán, nhả hàng giữ, hủy đơn, tất cả trong một transaction (`PendingOrderCloser`). Tiền vừa về thì đơn đã `PAID`, hủy như trên. Chưa rõ thì trả 503 `PAYMENT_NOT_SETTLED` và đơn giữ nguyên.
- Khách thấy `refundStatus` trong chi tiết đơn: `NONE`, `PENDING` (đã hủy, đang hoàn tiền) hoặc `REFUNDED`.

## Hệ quả

- (+) Không có đơn hủy mà kho chưa cộng, cũng không có đơn hủy mà không còn dấu vết của khoản nợ hoàn. Stripe lỗi lúc bấm hủy cũng không làm khách phải bấm lại.
- (+) Không giữ connection trong lúc chờ Stripe. Có test 50 lượt hủy cùng lúc, vượt cỡ pool.
- (+) Cùng mẫu với lưới an toàn của ADR-0010 (`LatePaymentRefunder`): hoàn qua cổng trước, rồi mới ghi `REFUNDED`.
- (−) Từ lúc hủy tới lúc hoàn có thể chậm vài phút nếu Stripe lỗi. Khách thấy "đang hoàn tiền".
- (−) Idempotency key của Stripe chỉ có hiệu lực 24 giờ. Nếu Stripe hoàn thành công mà ghi `REFUNDED` lỗi suốt hơn 24 giờ, lần gọi lại sẽ bị Stripe từ chối (`charge_already_refunded`) và job thử mãi. Ghi ở TD-23, xử lý khi có đối soát (M5).
- (−) Một khoản lỗi mãi (ví dụ đổi cổng giữa chừng) bị thử lại mỗi phút, không có lùi thời gian. Nếu có nhiều hơn cỡ lô (50) khoản như vậy thì chúng chiếm hết lô. Ghi ở TD-23.
- Xem lại khi có outbox chung (M6): cột `refund_requested_at` có thể chuyển thành một loại sự kiện trong outbox.
