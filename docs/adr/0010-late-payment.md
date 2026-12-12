# ADR-0010: Đơn thẻ chỉ hết hạn khi tiền không thể về; tiền về muộn thì hoàn tự động

- Trạng thái: Accepted (2026-12-12, DISC-02)
- Ngày: 2026-12-12
- Liên quan: FR-CHK-04, FR-CHK-07, FR-CHK-08, BD-09..11, TD-07, M3 plan D-7 và DISC-02 (§2.1), ORD-06, ORD-07, [ADR-0005](0005-inventory-reservation.md)

## Bối cảnh

- Đơn thẻ được giữ hàng 15 phút (FR-CHK-02). Job ORD-07 nhả hàng và chuyển đơn `EXPIRED` khi quá hạn.
- Tiền do Stripe xác nhận **bất đồng bộ** qua webhook. Webhook có thể tới trễ (mạng, Stripe retry tới 3 ngày), và PaymentIntent có thể đang ở `processing`.
- Nếu job hết hạn đơn rồi tiền mới về (TD-07), khách bị trừ tiền cho một đơn đã chết; `EXPIRED → PAID` không có trong state machine.
- Hàng đã nhả có thể đã được người khác giữ hoặc mua. Khách cũng có thể đã đặt đơn khác cho cùng giỏ (BD-09).
- PaymentIntent đã hủy (`canceled`) thì Stripe không cho thu tiền nữa.

## Các lựa chọn đã cân nhắc

1. **Hết hạn theo đồng hồ, tiền về muộn thì luôn hoàn tiền**: đơn giản, nhưng xảy ra mỗi lần webhook trễ hơn job, và khách mất hàng dù đã trả.
2. **Hết hạn theo đồng hồ, tiền về muộn thì kiểm kho**: còn đủ mọi dòng thì giữ lại đơn (`EXPIRED → PAID`, trừ kho trực tiếp không qua reservation), thiếu thì hoàn. Khách được hàng nhiều hơn, nhưng cần thêm chuyển trạng thái, thêm thao tác kho "bán nếu còn" (reservation đang UNIQUE theo đơn), và có thể bán cho người đã đặt đơn thay thế (mua hai lần).
3. **Thu tiền thủ công (manual capture)**: chỉ giữ tiền trên thẻ, thu khi chắc còn hàng. Hai bước với Stripe, giữ tiền tối đa 7 ngày, phức tạp hơn nhu cầu của M3.
4. **Chặn từ gốc**: job không hết hạn đơn khi tiền còn có thể về. Hỏi Stripe trước, hủy PaymentIntent trước khi nhả hàng. Giữ lựa chọn 1 làm lưới an toàn cho trường hợp còn sót.

## Quyết định

Chọn (4) + lưới an toàn của (1).

- Job hết hạn (ở `ordering`, chạy mỗi phút, ShedLock) với mỗi đơn `PENDING_PAYMENT` quá hạn sẽ hỏi trạng thái PaymentIntent:
  - `succeeded` → xử lý như webhook thành công (`PAID`, commit reservation); webhook tới sau thì bị dedupe.
  - `processing` → bỏ qua, lần chạy sau hỏi lại.
  - Trạng thái khác → hủy PaymentIntent. Hủy được thì `Payment` `CANCELED`, nhả hàng, đơn `EXPIRED`. Hủy lỗi (mạng) thì bỏ qua, lần sau thử lại. Stripe trả lỗi vì PaymentIntent vừa `succeeded` thì xử lý như `succeeded`.
- Webhook `payment_intent.succeeded` tới trước khi job chạy: reservation vẫn `ACTIVE` nên đơn `PAID` bình thường, dù đã quá 15 phút. Hạn 15 phút do job thực thi, webhook không kiểm.
- Đơn bị thay bởi đơn mới từ cùng giỏ (BD-09) đi cùng bước "hủy PaymentIntent rồi nhả".
- Lưới an toàn (BD-11): webhook thành công cho đơn `EXPIRED`/`CANCELLED` → gọi refund toàn bộ qua `PaymentGatewayPort`, `Payment` `REFUNDED`, log cảnh báo, đơn giữ nguyên trạng thái. Không có `EXPIRED → PAID`.

## Hệ quả

- (+) Khách đã trả tiền thì nhận hàng, trừ trường hợp hiếm còn sót. Với trường hợp đó khách được hoàn tiền tự động, không cần ai can thiệp.
- (+) State machine giữ nguyên ở M3. Không cần thao tác kho mới, reservation vẫn một dòng mỗi đơn.
- (−) Job gọi Stripe cho mỗi đơn quá hạn: chậm hơn một câu UPDATE. Với lưu lượng M3 chấp nhận được; làm theo lô nhỏ và không giữ khóa DB trong lúc gọi Stripe.
- (−) Hàng có thể bị giữ quá 15 phút khi Stripe báo `processing` hoặc không gọi được Stripe. Xem lại nếu đo thấy giữ lâu.
- (−) Lưới an toàn vẫn làm khách mất đơn đã trả (được hoàn tiền). Nếu số liệu thật cho thấy xảy ra thường xuyên thì cân nhắc lựa chọn 2 bằng một ADR mới.

## Cập nhật (ARCH-01, 2026-12-12)

Quyết định giữ nguyên; chỗ thực hiện đổi theo [ADR-0012](0012-payment-module.md): thanh toán nằm ở module `payment`, cổng sau `PaymentProviderPort` (thay `PaymentGatewayPort`). Job hủy các **lần thử** còn mở rồi đóng thanh toán (`Payment` `CLOSED`, lần thử `CANCELED`) cùng transaction nhả hàng. Lưới an toàn hoàn **lần thử** nhận tiền muộn (lần thử `REFUNDED`); thanh toán vẫn `CLOSED`, đơn giữ nguyên. Lần thử tạo đúng lúc đơn vừa đóng cũng được ghi lại và hủy ở cổng ngay, nên không còn PaymentIntent nào bị bỏ sót.
