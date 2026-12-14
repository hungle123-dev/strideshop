# Danh sách đơn của một tài khoản: đo trước/sau index (ORD-08)

| | |
|---|---|
| **Câu hỏi** | `GET /orders` lấy một trang đơn của một tài khoản, mới nhất trước, và đếm tổng. Bảng `ordering.orders` chỉ lớn lên và chưa có index nào trên `customer_id`. Cần index nào? |
| **Kết luận** | `ix_orders_customer_placed_at (customer_id, placed_at DESC) WHERE customer_id IS NOT NULL` (V18). Một trang: 27,0 ms → 0,4 ms. Đếm: 23,6 ms → 0,07 ms, chỉ đọc index |
| **Dữ liệu** | Tự sinh trong schema tạm `perf_hist` (xóa sau khi đo), cột rộng như bảng thật: 500.000 đơn (~1 năm), mỗi đơn 2 dòng hàng; một nửa là đơn guest, một nửa chia cho 25.000 tài khoản (~10 đơn), một tài khoản có 300 đơn |
| **SQL đo** | [customer-orders.sql](customer-orders.sql) — câu của `OrderHistoryJdbcAdapter` |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, cấu hình mặc định. 2026-12-14 |

Tái hiện:

```bash
docker compose -f infra/docker/docker-compose.yml up -d
docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/customer-orders.sql
```

## Kết quả

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| Trước, trang 1 | `Parallel Seq Scan` (loại 499.990 dòng) | 27,007 ms | 13.614 |
| Trước, đếm | `Parallel Seq Scan` | 23,639 ms | 13.522 |
| Sau, trang 1 | `Index Scan using ix_orders_customer_placed_at` | 0,378 ms | 103 |
| Sau, đếm | `Index Only Scan` | 0,066 ms | 4 |
| Sau, trang 1 của tài khoản 300 đơn | `Index Scan`, dừng sau 11 đơn | 0,327 ms | 108 |
| Sau, trang cuối của tài khoản 300 đơn | `Index Scan`, đọc cả 300 đơn | 2,848 ms | 2.980 |
| Sau, generic plan | `Index Scan using ix_orders_customer_placed_at` | 0,498 ms | 103 |

- **Vì sao có `placed_at DESC` trong index**: các đơn đã nằm sẵn theo thứ tự cần trả, nên PostgreSQL đọc đủ một trang là dừng, không đọc hết rồi mới sắp xếp. Thấy rõ ở tài khoản 300 đơn.
- **Vì sao là index một phần**: đơn guest có `customer_id` NULL, không ai tìm theo tài khoản. Index còn 9,9 MB thay vì 17 MB. Khác `uk_orders_pending_cart`, ở đây `customer_id = $1` tự nó đã loại NULL nên generic plan vẫn dùng được index.
- **Thứ tự phụ `order_number`** không nằm trong index: chỉ để hai đơn trùng thời điểm luôn ra cùng thứ tự giữa các trang, PostgreSQL sắp nốt trong bộ nhớ (`Incremental Sort`).
- **Phân trang bằng `OFFSET`**: trang càng xa càng đọc nhiều, nhưng 300 đơn mới 2,8 ms, không cần keyset.
