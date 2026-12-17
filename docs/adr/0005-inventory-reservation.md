# ADR-0005: Reserve tồn kho bằng conditional update khi bắt đầu thanh toán

- Trạng thái: Accepted
- Ngày: 2026-12-10
- Liên quan: FR-CHK-02..04, NFR-CONS-01, BD-01, [05-database-design §5](../05-database-design.md#5-concurrency-cho-tồn-kho-trái-tim-của-hệ-thống)

## Bối cảnh
- Nhiều khách có thể cùng mua SKU cuối cùng; tuyệt đối không oversell.
- Thanh toán thẻ mất 30 s – vài phút; trong lúc đó hàng phải được giữ.
- Không muốn giữ hàng khi khách chỉ để trong giỏ (gom hàng).

## Các lựa chọn đã cân nhắc
1. **Trừ kho khi thanh toán thành công (không reserve)** — (−) hai người cùng thanh toán đôi cuối, một người trả tiền xong mới biết hết hàng → phải refund, trải nghiệm tệ.
2. **Reserve khi thêm vào giỏ** — (−) giỏ bị bỏ quên khóa hàng; dễ bị bot lợi dụng.
3. **Reserve khi bắt đầu thanh toán, 15 phút, bằng `SELECT … FOR UPDATE`** — đúng nhưng 2 round-trip, giữ lock lâu hơn.
4. **Reserve khi bắt đầu thanh toán, 15 phút, bằng conditional atomic `UPDATE … WHERE on_hand - reserved >= :qty`**, nhiều dòng trong 1 transaction theo thứ tự `sku_id`.

## Quyết định
Chọn (4). DB có thêm `CHECK (on_hand - reserved >= 0)` làm lưới an toàn. Job mỗi phút release reservation hết hạn (`FOR UPDATE SKIP LOCKED`). Webhook thanh toán thành công thì `commit` (trừ `on_hand` và `reserved`).

## Hệ quả
- (+) Không oversell kể cả dưới tải đồng thời (kiểm chứng bằng `CheckoutConcurrencyIT` và k6 `last-pair.js`).
- (+) Một câu SQL, dễ test, dễ hiểu.
- (−) Hot row khi hàng nghìn người cùng mua 1 SKU → không đủ cho Drop; giải pháp riêng ở [12-scaling-flash-sale](../12-scaling-flash-sale.md).
- (−) Webhook tới sau khi reservation hết hạn là ca biên cần xử lý (runbook RB-01).

> **Cập nhật 2026-12-17.** Quyết định giữ nguyên. Job hết hạn không dùng `FOR UPDATE SKIP LOCKED` vì phải hỏi Stripe trước khi nhả ([ADR-0010](0010-late-payment.md)); ShedLock và `@Version` chặn chạy chồng. Không có `last-pair.js`: ca tranh đôi cuối do `CheckoutConcurrencyIT` và `StockReservationConcurrencyIT` kiểm.
