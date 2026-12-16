# Danh sách đơn cho staff: đo truy vấn (WEB-16, TD-25)

| | |
|---|---|
| **Câu hỏi** | `GET /admin/orders` sắp theo `placed_at` trên cả bảng `orders`, lọc `status` không có index ([review M4](../reviews/2026-12-15-m4.md) R-4). Có cần thêm index không? |
| **Kết luận** | **Chưa cần index**: 50.000 đơn thì mọi trang đầu mất 6–25 ms. Chỗ chậm thật là **trang cuối: 0,7–0,9 s**, vì PostgreSQL cộng số lượng cho cả 50.000 đơn rồi mới bỏ 49.980 đơn đầu. **Sửa câu SQL**: chọn 20 đơn của trang trước, rồi mới cộng số lượng cho 20 đơn đó → 36–75 ms |
| **Dữ liệu** | 50.000 đơn trải đều gần một năm, mỗi đơn 2 dòng hàng. 30 đơn mới nhất chờ xử lý, 120 đang chuẩn bị, 450 đang giao, còn lại đã giao / hủy / hết hạn |
| **SQL đo** | [staff-orders.sql](staff-orders.sql) |
| **Môi trường** | PostgreSQL 16 (Docker Desktop), Windows 11, cấu hình mặc định, dữ liệu đã nằm trong bộ nhớ. Chạy hai lần. 2026-12-16 |

Tái hiện (database tạm, **không** chạy trên DB dev hay DB thật):

```bash
docker run -d --name perf-pg -e POSTGRES_PASSWORD=perf -e POSTGRES_DB=perf postgres:16-alpine
docker exec strideshop-postgres-1 pg_dump -U app -d strideshop --schema-only --no-owner --no-privileges \
  -n ordering | docker exec -i perf-pg psql -q -U postgres -d perf
docker exec -i perf-pg psql -U postgres -d perf < docs/perf/staff-orders.sql
docker rm -f perf-pg
```

## Kết quả

| Truy vấn | Câu cũ | Câu mới | Câu mới + index `(placed_at, order_number)` |
|---|---|---|---|
| Trang đầu, không lọc | 21–24 ms | 19–21 ms | 0,4–0,6 ms |
| **Trang cuối (trang 2.500)** | **699–936 ms**, 251.361 buffer | **36–75 ms**, 1.461 buffer | 10–12 ms |
| Trang đầu, `status=PROCESSING` | | 6–7 ms | 0,4–0,9 ms |
| Một ngày | | 6 ms | |
| `count(*)`, không lọc | 5 ms | không đổi | |
| `count(*)`, `status=PROCESSING` | 5 ms | không đổi | |

- **Trang cuối không phải trường hợp hiếm**: thanh phân trang luôn có nút tới trang cuối, một lần bấm là tới.
- **Vì sao chưa thêm index**: index rút 20 ms còn dưới 1 ms, người dùng không thấy khác, mà chỉ vài nhân viên gọi API này. Đổi lại là 2 MB index phải ghi thêm ở mỗi lần đặt đơn và mỗi lần đổi trạng thái.
- **Khi nào xem lại**: thời gian quét tăng theo số đơn (khoảng 0,4 ms mỗi 1.000 đơn). Khi bảng tới khoảng 500.000 đơn, hoặc màn hình này thấy chậm, thì thêm `(placed_at DESC, order_number DESC)` và đo lại.
