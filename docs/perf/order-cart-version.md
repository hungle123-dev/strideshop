# Index chặn hai đơn từ cùng một giỏ: đo chi phí ghi (ORD-11)

> **Đã bỏ ở V30 (REV-07, [ADR-0016](../adr/0016-cart-leaves-at-order.md))**: đặt đơn trừ hàng khỏi giỏ trong cùng transaction, nên khóa lạc quan của giỏ đã chặn hai tab đặt cùng một giỏ. Số đo dưới đây giữ lại làm lịch sử.

| | |
|---|---|
| **Câu hỏi** | `uk_orders_cart_version (cart_id, cart_version) WHERE status NOT IN ('CANCELLED', 'EXPIRED')` (V22, [m4-plan D-10](../sprints/m4-plan.md#22-quyết-định-kỹ-thuật)) không phục vụ câu đọc nào: nó chỉ để database từ chối đơn thứ hai của cùng một trạng thái giỏ. Vậy mỗi lần đặt đơn phải trả thêm bao nhiêu, và index chiếm bao nhiêu chỗ? |
| **Kết luận** | Giữ index. Mỗi đơn mới tốn thêm **3 buffer**, thời gian vẫn quanh 0,05–0,15 ms (sai số giữa các lần đo lớn hơn phần chênh lệch). Index cỡ 17 MB cho 500.000 đơn, ngang khóa chính. Đặt đơn vốn đã ghi hơn chục dòng (giữ hàng, sổ kho, thanh toán, idempotency…) trong một transaction, nên phần thêm này không đáng kể |
| **Dữ liệu** | Tự sinh trong schema tạm `perf_cartver` (xóa sau khi đo): 500.000 đơn (~1 năm, 1 đơn/phút), mỗi đơn một giỏ. 85% đơn còn hiệu lực, 10% `CANCELLED`, 4% `EXPIRED`, 1% `PENDING_PAYMENT`. Bảng có sẵn khóa chính, `uk_orders_order_number`, `uk_orders_pending_cart` như bảng thật |
| **SQL đo** | [order-cart-version.sql](order-cart-version.sql): `EXPLAIN (ANALYZE, BUFFERS)` một lần `INSERT` một đơn, và một lần `INSERT` 1.000 đơn, trước và sau khi tạo index. Mỗi lần đo trong transaction rồi `ROLLBACK` |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, cấu hình mặc định. 2026-12-15, chạy 2 lần |

Tái hiện:

```bash
docker compose -f infra/docker/docker-compose.yml up -d
docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/order-cart-version.sql
```

## Kết quả

| | Một đơn: thời gian | Một đơn: buffer | 1.000 đơn: thời gian | 1.000 đơn: buffer |
|---|---|---|---|---|
| Trước (không có index) | 0,070 / 0,133 ms | 5 | 8,4 / 9,2 ms | 5.089 |
| Sau (có `uk_orders_cart_version`) | 0,056 / 0,146 ms | 8 (+1 đọc đĩa) | 53,3 / 28,4 ms | ~10.450 (~800 đọc đĩa) |

Mỗi ô có hai số là kết quả của hai lần chạy.

- **Một đơn, trường hợp của mỗi lần đặt hàng**: thêm 3 buffer, gồm các trang của nhánh B-tree từ gốc xuống lá và trang lá được ghi. Thời gian nằm trong sai số đo.
- **1.000 đơn trong một câu** chậm hơn rõ (8 → 28–53 ms) vì index vừa tạo còn nằm trên đĩa: khoảng 800 trang phải đọc lên (`read=`), và `cart_id` là UUID ngẫu nhiên nên mỗi đơn rơi vào một trang lá khác nhau. Shop không bao giờ ghi 1.000 đơn trong một câu; số này chỉ để thấy chi phí tăng theo số dòng ra sao khi cache còn lạnh.
- **Vì sao là index một phần**: đơn đã hủy hoặc hết hạn không còn giữ "phiên bản giỏ" nào. Bỏ chúng ra khỏi index thì khách đặt lại đúng giỏ đó được, ví dụ hủy đơn COD rồi đặt lại khi hàng còn trong giỏ. Index cũng nhỏ đi khoảng 14%.
- **Vì sao không thay bằng khóa dòng giỏ** (`SELECT … FOR UPDATE` trên `cart.cart`): hàng đã mua chỉ rời giỏ **sau** commit (TD-10). Tab thứ hai chờ được khóa xong vẫn đọc ra giỏ còn nguyên hàng, nên vẫn đặt được đơn thứ hai. Còn index thì so trên chính dữ liệu đã commit, và lần ghi tới sau phải chờ lần trước commit xong rồi mới bị từ chối.
- **Hai đơn thẻ cùng phiên bản giỏ** vi phạm cả `uk_orders_pending_cart` lẫn index mới. PostgreSQL kiểm các index theo thứ tự đã tạo, nên lỗi luôn là `uk_orders_pending_cart` → 409 `CHECKOUT_IN_PROGRESS` như trước (REV-02). `OrderPersistenceAdapterIT` có test giữ hành vi này.
