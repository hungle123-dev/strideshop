# ADR-0012: Module `payment` riêng, một đơn nhiều lần thử trả tiền

- Trạng thái: Accepted (2026-12-12)
- Ngày: 2026-12-12
- Liên quan: FR-CHK-04, FR-CHK-06..08, BD-09..11, BD-14, BD-16, TD-12, ARCH-01, [ADR-0010](0010-late-payment.md), [ADR-0011](0011-bounded-contexts.md)

## Bối cảnh

- Tới ORD-07, thanh toán nằm trong `ordering`: aggregate `Payment` (một đơn thẻ một dòng `ordering.payment`, BD-16), `PaymentGatewayPort`, adapter Stripe/giả, webhook, hoàn tiền muộn, job hỏi cổng trước khi hết hạn.
- Tầng application của `ordering` đang nói ngôn ngữ của Stripe: `PaymentIntentStatus`, `createPaymentIntent`, tên sự kiện `"payment_intent.succeeded"` truyền vào service, event id giả `"poll:" + ref`.
- `Payment` chỉ được tạo khi khách mở bước trả tiền. Nếu đơn vừa bị đóng (hết hạn, bị thay) thì PaymentIntent tạo ngay sau đó không bị hủy, chỉ còn trông vào lưới hoàn tiền BD-11 (giới hạn đã ghi ở ORD-07).
- Sắp tới: cổng thứ hai kiểu chuyển trang (MoMo: mã QR hết hạn sau khoảng 10 phút, khách bấm "Quay về" để thử lại hoặc đổi cách trả), hoàn tiền khi hủy đơn đã trả (M4), trả hàng (M5), đối soát giao dịch cho staff. Cả ba cần **nhiều lần thử trên một đơn** và **hoàn tiền theo từng giao dịch**, điều mà "một đơn một `Payment` một PaymentIntent" không chứa được.

## Các lựa chọn đã cân nhắc

1. **Giữ trong `ordering`, làm sạch tên gọi**: ít việc; nhưng đối soát, hoàn tiền, cổng mới vẫn dồn vào module đơn hàng, và quan hệ "đơn ↔ tiền" vẫn ngầm trong cùng transaction không ai kiểm.
2. **Tách module, giữ một `Payment` mỗi đơn**: ranh giới đúng, nhưng phải mở lại mô hình khi có MoMo.
3. **Tách module, `Payment` gồm nhiều `PaymentAttempt`**: ranh giới và mô hình đủ cho lộ trình; việc nhiều hơn ngay bây giờ.

## Quyết định

Chọn (3).

**Mô hình** (`payment/domain`):

- `Payment` (aggregate root), **một cho mỗi đơn trả trực tuyến**, tạo cùng transaction đặt đơn thẻ. Trạng thái: `AWAITING` (nhận lần thử) → `PAID` | `CLOSED` (đơn kết thúc, tiền không thể về nữa); `PAID → REFUNDED`.
- `PaymentAttempt` (entity trong `Payment`): một lần khách trả ở cổng (`provider`, `providerRef`). Trạng thái: `OPEN` → `SUCCEEDED` | `CANCELED`; `SUCCEEDED → REFUNDED`.
- Bất biến:
  - Tối đa một lần thử làm `Payment` thành `PAID` (`paidRef`).
  - Chỉ `CLOSED` khi không còn lần thử `OPEN` (BD-10: chỉ kết thúc khi tiền không thể về).
  - Lần thử nào cũng được ghi lại, kể cả khi `Payment` đã hết nhận: tiền về cho lần thử đó thì hoàn (BD-11), không bao giờ gặp `providerRef` lạ.
  - Mỗi lần thử hoàn tối đa một lần, luôn hoàn toàn bộ (BD-16 sửa theo).
- Domain event `PaymentSucceededEvent(orderId, providerRef)`.

**Giao tiếp với `ordering`** (`ordering` → `payment`, không chiều ngược lại):

| Khi | `ordering` gọi | Transaction |
|---|---|---|
| Đặt đơn thẻ | `OpenPaymentUseCase` | Cùng transaction đặt đơn |
| Khách mở bước trả tiền | `StartPaymentAttemptUseCase` | Không (gọi cổng); ghi lần thử trong transaction ngắn của `payment` |
| Hết hạn, bị thay (trước khi đóng) | `SettlePaymentUseCase` → `CLOSABLE`/`PAID`/`UNDECIDED` | Không (gọi cổng) |
| Đóng đơn | `ClosePaymentUseCase` (`false` nếu còn lần thử mở) | Bắt buộc trong transaction đóng đơn (`MANDATORY`) |

- `payment` báo `ordering` bằng `PaymentSucceededEvent`. Listener ở `ordering/infrastructure/event` nghe **đồng bộ** (`@EventListener`, cùng transaction): đơn `PAID` và trừ kho cùng commit với `Payment` `PAID`, lỗi thì rollback cả hai, cổng gửi lại webhook.
- `Payment` `AWAITING` ⇔ đơn `PENDING_PAYMENT`: hai bên chỉ đổi trạng thái trong cùng một transaction; `@Version` ở cả hai chặn ghi chồng.

**Cổng thanh toán**: port `PaymentProviderPort` nói ngôn ngữ chung (`createAttempt`, `resumeAttempt`, `status`, `cancel`, `refund`; trạng thái `OPEN`/`PROCESSING`/`SUCCEEDED`/`CANCELED`). Stripe và cổng giả là adapter; MoMo sau này cũng vậy (cổng không hủy được thì `cancel` trả `OPEN` cho tới khi hạn của cổng qua). Idempotency key gửi cổng là `<paymentId>-<số thứ tự lần thử>`.

**Dữ liệu**: schema `payment` (V14): `payment.payment`, `payment.payment_attempt`, `payment.processed_provider_event` (chuyển từ `ordering.processed_webhook_event`). Dữ liệu cũ được chuyển trong migration; `ordering.payment` bị xóa. Đơn thẻ đang chờ mà chưa có dòng thanh toán được tạo `Payment` `AWAITING`.

**API**: không đổi đường dẫn (`POST /checkout/orders/{n}/payment`, `POST /webhooks/stripe`). Mã lỗi: thêm `PAYMENT_CLOSED` (409); đặt đơn mới khi thanh toán của đơn cũ chưa ngã ngũ đổi từ `PAYMENT_PROVIDER_UNAVAILABLE` sang `PREVIOUS_ORDER_PAYMENT_PENDING` (503).

## Hệ quả

- (+) Thêm cổng là thêm adapter; tầng application của `payment` không biết Stripe.
- (+) Hết giới hạn của ORD-07: `Payment` có từ lúc đặt đơn, đóng xong thì lần thử mới bị hủy ngay, tiền lỡ về được hoàn.
- (+) Đối soát giao dịch và hoàn tiền khi hủy hoặc trả hàng (M4, M5) có sẵn chỗ và dữ liệu (`payment_attempt`).
- (−) Đơn `PAID` đi qua một event đồng bộ thay vì một lời gọi trong cùng hàm; khi chuyển sang outbox (M6, TD-02), listener này phải giữ cùng transaction hoặc đổi sang cơ chế bù.
- (−) Migration chuyển dữ liệu giữa hai schema; viết một lần, có IT kiểm.
- Xem lại khi: cần thanh toán không gắn với đơn (ví, thuê bao), hoặc cổng có mô hình không hợp `PaymentAttempt`.
