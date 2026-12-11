# Job hết hạn reservation: đo trước/sau index (ORD-01)

| | |
|---|---|
| **Câu hỏi** | Job ORD-07 mỗi phút tìm reservation `ACTIVE` đã quá hạn. Bảng `inventory.reservation` chỉ lớn lên (đơn xong vẫn giữ dòng `COMMITTED`/`RELEASED`). Có cần index không, index nào? |
| **Kết luận** | Cần. Không index: quét cả bảng, 19,6 ms và 6.277 buffer ở 500 nghìn dòng, tăng tuyến tính theo số đơn. Index một phần `ix_reservation_active_expiry (expires_at) WHERE status = 'ACTIVE'`: 0,065 ms, 103 buffer, index 16 kB vì chỉ chứa các lượt giữ hàng đang chạy |
| **Dữ liệu** | Tự sinh trong schema tạm `perf_res` (xóa sau khi đo): 500.000 reservation đã xong (~1 năm, 1 đơn/phút), 300 `ACTIVE` trong đó 50 đã quá hạn |
| **SQL đo** | [reservation-expiry.sql](reservation-expiry.sql) — câu job dự kiến dùng: `… WHERE status = 'ACTIVE' AND expires_at <= now() ORDER BY expires_at LIMIT 100 FOR UPDATE SKIP LOCKED` |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, cấu hình mặc định. 2026-12-11 |

Tái hiện:

```bash
docker compose -f infra/docker/docker-compose.yml up -d
docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/reservation-expiry.sql
```

## Kết quả

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| Trước | `Seq Scan` (loại 500.250 dòng) → `Sort` → `LockRows` | 19,641 ms | 6.277 |
| Sau | `Index Scan using ix_reservation_active_expiry` → `LockRows` | 0,065 ms | 103 |

- Không dùng index `(status, expires_at)` đầy đủ: ~99,9% dòng không còn `ACTIVE`, đưa chúng vào index chỉ làm index to ra và chậm ghi.
- Dòng đổi khỏi `ACTIVE` (commit/release) thì rời index, nên index giữ nhỏ dù bảng lớn dần.
- Đo lại ở ORD-07 với câu SQL thật của adapter.
