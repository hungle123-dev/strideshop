# Architecture Decision Records

Đọc [G3.10 ADR, design doc, RFC](file:///D:/LearningSE/Lessons/gd3-thiet-ke/10-adr-design-doc.md) trước. Mỗi quyết định khó đảo ngược có một file `NNNN-ten-ngan.md`. ADR **không sửa** sau khi Accepted; muốn đổi thì viết ADR mới và đánh dấu cái cũ `Superseded by NNNN`.

| ADR | Tiêu đề | Trạng thái |
|---|---|---|
| [0001](0001-modular-monolith.md) | Modular monolith thay vì microservices | Accepted |
| [0002](0002-postgresql.md) | PostgreSQL làm CSDL chính | Accepted |
| [0003](0003-auth-jwt-refresh-cookie.md) | JWT access token ngắn hạn + refresh token xoay vòng trong cookie | Accepted |
| [0004](0004-nextjs-rendering.md) | Chiến lược render Next.js theo loại trang | Accepted |
| [0005](0005-inventory-reservation.md) | Reserve tồn kho bằng conditional update khi bắt đầu thanh toán | Accepted |
| [0006](0006-spring-boot-4.md) | Spring Boot 4.x làm nền tảng backend | Accepted |
| [0007](0007-lean-hexagonal-style.md) | Cấu trúc và cách viết backend: hexagonal bản gọn | Accepted |
| [0008](0008-search-read-model.md) | PLP là module `search` đọc thẳng bảng catalog + inventory | Accepted |
| [0009](0009-frontend-structure.md) | Frontend chia theo module nghiệp vụ, khuôn thư mục cố định | Accepted |
| [0010](0010-late-payment.md) | Đơn thẻ chỉ hết hạn khi tiền không thể về; tiền về muộn thì hoàn tự động | Accepted |
| [0011](0011-bounded-contexts.md) | Bản đồ bounded context và cách đặt module | Accepted |
| [0012](0012-payment-module.md) | Module `payment` riêng, một đơn nhiều lần thử trả tiền | Accepted |
| [0013](0013-refund-on-cancel.md) | Hoàn tiền khi hủy đơn: ghi nợ hoàn cùng transaction hủy, gọi cổng sau commit, job thử lại | Accepted |
| [0014](0014-transactional-outbox.md) | Phản ứng phụ đi qua outbox trong PostgreSQL: ít nhất một lần, bên nhận tự chặn trùng | Accepted; dọn giỏ superseded by 0016 |
| [0015](0015-rabbitmq-after-outbox.md) | RabbitMQ đứng sau outbox: mỗi bên nhận một queue, thử lại bằng queue chờ, hỏng mãi thì vào queue lỗi | Accepted |
| [0016](0016-cart-leaves-at-order.md) | Hàng rời giỏ ngay lúc đặt đơn, trong cùng transaction; phiên bản giỏ là cơ chế duy nhất chống đặt trùng | Accepted |
| [0017](0017-search-in-postgresql.md) | Tìm kiếm và facet: PostgreSQL hay OpenSearch | Accepted |

## Mẫu

```markdown
# ADR-XXXX: <Tiêu đề quyết định>

- Trạng thái: Proposed | Accepted | Superseded by XXXX
- Ngày: YYYY-MM-DD
- Liên quan: FR/NFR, story

## Bối cảnh
Sự thật và ràng buộc dẫn tới cần quyết định (không ý kiến).

## Các lựa chọn đã cân nhắc
1. A — ưu / nhược
2. B — ưu / nhược

## Quyết định
Chọn gì, cụ thể đến mức kiểm tra được.

## Hệ quả
(+) … (−) … Điều kiện xem lại quyết định.
```
