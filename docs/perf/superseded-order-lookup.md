# Tìm đơn chờ trả tiền của một giỏ: đo trước/sau index (ORD-07)

> **Đã bỏ ở V30 (REV-07, [ADR-0016](../adr/0016-cart-leaves-at-order.md))**: BD-09 không còn, không ai tra đơn chờ của một giỏ nữa. Số đo dưới đây giữ lại làm lịch sử.

| | |
|---|---|
| **Câu hỏi** | BD-09: mỗi lần đặt đơn, `PlaceOrderService` tìm đơn `PENDING_PAYMENT` cùng `cart_id` để thay. Bảng `ordering.orders` chỉ lớn lên và không có index nào trên `cart_id`. Có cần index không, index nào? |
| **Kết luận** | Cần. Không index: quét song song cả bảng, 22 ms và 12.829 buffer ở 500 nghìn đơn, trên **mọi** lần đặt đơn. Index một phần `uk_orders_pending_cart (cart_id) WHERE status = 'PENDING_PAYMENT'` (V13): 0,03 ms, 3 buffer, index 32 kB vì chỉ chứa đơn đang chờ. Điều kiện: `status` phải là hằng trong câu SQL |
| **Dữ liệu** | Tự sinh trong schema tạm `perf_ord` (xóa sau khi đo), cột rộng như bảng thật: 500.000 đơn đã xong (~1 năm, 1 đơn/phút, trộn `PAID`/`CONFIRMED_COD`/`DELIVERED`/`EXPIRED`/`CANCELLED`), 300 đơn thẻ `PENDING_PAYMENT` |
| **SQL đo** | [superseded-order-lookup.sql](superseded-order-lookup.sql) — câu Hibernate sinh cho `OrderJpaRepository.findPendingByCartId`: `SELECT … FROM ordering.orders WHERE cart_id = ? AND status = 'PENDING_PAYMENT'` |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, cấu hình mặc định. 2026-12-12 |

Tái hiện:

```bash
docker compose -f infra/docker/docker-compose.yml up -d
docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/superseded-order-lookup.sql
```

## Kết quả

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| Trước | `Parallel Seq Scan` (loại 500.299 dòng) | 22,091 ms | 12.829 |
| Sau, giỏ có đơn chờ | `Index Scan using uk_orders_pending_cart` | 0,030 ms | 3 |
| Sau, giỏ không có đơn chờ (lần đặt đầu, hay gặp nhất) | `Index Scan using uk_orders_pending_cart` | 0,036 ms | 2 |
| Generic plan, `status = $2` | `Parallel Seq Scan` | 21,051 ms | 12.829 |
| Generic plan, `status = 'PENDING_PAYMENT'` | `Index Scan using uk_orders_pending_cart` | 0,043 ms | 3 |

- Hai dòng cuối là lý do repository dùng `@Query` với `OrderStatus.PENDING_PAYMENT` viết thẳng (Hibernate sinh `status='PENDING_PAYMENT'`), không dùng `findByCartIdAndStatus(cartId, status)`. Driver PostgreSQL chuyển sang prepared statement phía server sau 5 lần chạy; khi đó planner có thể chọn generic plan, mà với tham số thì không chứng minh được điều kiện `WHERE` của index một phần.
- Không index đầy đủ `(cart_id)`: gần như mọi đơn có `cart_id` riêng, index sẽ to bằng số đơn mà chỉ có ích cho vài trăm dòng đang chờ. Đơn rời `PENDING_PAYMENT` (trả, hết hạn, bị thay) thì rời index.

## REV-02 (2026-12-12): index thành `UNIQUE`

Đặt đơn từ hai tab cùng lúc: cả hai tra đơn chờ của giỏ **ngoài** transaction đặt đơn (phải gọi cổng thanh toán trước), cùng thấy chưa có, nên cùng tạo đơn chờ. Index đổi thành `CREATE UNIQUE INDEX uk_orders_pending_cart … WHERE status = 'PENDING_PAYMENT'` để lần ghi sau vấp ràng buộc (409 `CHECKOUT_IN_PROGRESS`). Đo lại bằng cùng script: kế hoạch và số đo không đổi (0,031 ms, 3 buffer; giỏ không có đơn chờ 0,060 ms; generic plan có `status` là hằng 0,035 ms), index vẫn 32 kB.
