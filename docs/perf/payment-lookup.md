# Tra thanh toán theo ref, theo đơn, và nạp lần thử: đo trước/sau index (ARCH-01)

| | |
|---|---|
| **Câu hỏi** | Module `payment` (V14, [ADR-0012](../adr/0012-payment-module.md)) tra thanh toán theo ba đường: theo `provider_ref` khi webhook tới, theo `order_id` khi bắt đầu trả hoặc chốt tiền, và nạp các lần thử của một thanh toán theo `payment_id`. Hai bảng chỉ lớn dần. Các unique constraint của V14 có đủ cho cả ba đường không? |
| **Kết luận** | Đủ, không cần index riêng. Chỉ có khóa chính: cả ba đều quét song song cả bảng, 17–29 ms và 8–10 nghìn buffer ở 500 nghìn thanh toán. Với ba unique constraint của V14: 0,03–0,09 ms và 4–8 buffer. `uk_payment_attempt_ref` phải đặt `provider_ref` ở cột đầu (V14 đã đặt): webhook chỉ biết ref, không biết cổng. `uk_payment_attempt_position (payment_id, position)` vừa phục vụ việc nạp lần thử vừa trả sẵn thứ tự, nên không còn bước `Sort` |
| **Dữ liệu** | Tự sinh trong schema tạm `perf_pay` (xóa sau khi đo): 500.000 thanh toán (~1 năm, 1 đơn thẻ/phút), 599.235 lần thử (mỗi thanh toán 1 lần, ~1/4 số đã trả có lần thử thứ hai) |
| **SQL đo** | [payment-lookup.sql](payment-lookup.sql): câu Hibernate sinh cho `PaymentJpaRepository` (`findByProviderRef` JOIN lần thử, nạp `attempts` theo `payment_id ORDER BY position`, `findByOrderId`). Ép generic plan (`plan_cache_mode = force_generic_plan`) như prepared statement của JDBC |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, cấu hình mặc định. 2026-12-12 |

Tái hiện:

```bash
docker compose -f infra/docker/docker-compose.yml up -d
docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/payment-lookup.sql
```

## Kết quả

| Đường tra | Trước: kế hoạch | Trước: thời gian, buffer | Sau: kế hoạch | Sau: thời gian, buffer |
|---|---|---|---|---|
| Theo `provider_ref` (webhook) | `Parallel Seq Scan` trên `payment_attempt` → `Nested Loop` khóa chính `payment` | 28,847 ms, 9.912 | `Index Scan using uk_payment_attempt_ref` → `Nested Loop` khóa chính `payment` | 0,089 ms, 8 |
| Lần thử theo `payment_id` | `Parallel Seq Scan` → `Sort` theo `position` | 18,981 ms, 9.908 | `Index Scan using uk_payment_attempt_position` (không `Sort`) | 0,032 ms, 4 |
| Theo `order_id` | `Parallel Seq Scan` trên `payment` | 17,497 ms, 8.197 | `Index Scan using uk_payment_order` | 0,074 ms, 4 |

Kích thước index ở 500 nghìn thanh toán: `uk_payment_attempt_ref` 39 MB, `uk_payment_attempt_position` 23 MB, `uk_payment_order` 15 MB.

- Ba index này đều là index của ràng buộc mà V14 cần sẵn vì lý do đúng đắn dữ liệu: một thanh toán cho mỗi đơn, vị trí lần thử không trùng (chặn hai lần ghi cùng lúc), một ref chỉ thuộc một lần thử. Không thêm index nào chỉ để tra nhanh.
- Bản đầu của V14 đặt `UNIQUE (provider, provider_ref)`. Với thứ tự đó, câu tra theo ref không dùng được index vì thiếu điều kiện trên cột đầu. Đã đổi thành `(provider_ref, provider)` trước khi đo.
- `ix` riêng cho `payment.status` (để đối soát, M5) chưa cần: chưa có câu truy vấn nào lọc theo trạng thái. Đo khi có.
