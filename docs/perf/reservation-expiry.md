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

## Đo lại ở ORD-07 (2026-12-12)

Câu thật của `OverdueHoldsJdbcAdapter`: `SELECT order_id … WHERE status = 'ACTIVE' AND expires_at <= $1 ORDER BY expires_at LIMIT $2`, ép generic plan (`plan_cache_mode = force_generic_plan`) như prepared statement của JDBC sau vài lần chạy. Không còn `FOR UPDATE SKIP LOCKED`: job gọi Stripe cho từng đơn nên không giữ transaction (và khóa dòng) qua cả lô; hai lần chạy chồng nhau do ShedLock và optimistic lock chặn (xem [m3-plan ORD-07](../sprints/m3-plan.md#ord-07--job-hết-hạn-reservation--đơn-thay-thế-5-sp)).

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| ORD-07, lô 50 | `Index Scan using ix_reservation_active_expiry` → `Limit` | 0,033 ms | 3 |

`status = 'ACTIVE'` là hằng trong câu SQL, nên generic plan vẫn dùng được index một phần (tham số thì không, xem [superseded-order-lookup.md](superseded-order-lookup.md)).

## REV-02 (2026-12-12): bỏ qua lượt giữ đang hoãn

Job không đóng được đơn (cổng `processing`, cổng lỗi, lỗi khác) thì đặt `expiry_check_after = now + 5 phút` cho lượt giữ. Câu của adapter thêm `AND (expiry_check_after IS NULL OR expiry_check_after <= $1)`. Trước đó, 50 đơn chưa ngã ngũ lâu nhất luôn đứng đầu lô, nên các đơn quá hạn khác không bao giờ tới lượt. Đo với thêm 100 lượt giữ quá hạn **cũ nhất**, tất cả đang hoãn:

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| Lô 50, 100 lượt đang hoãn đứng trước | `Index Scan using ix_reservation_active_expiry` (`Rows Removed by Filter: 100`) → `Limit` | 0,054 ms | 5 |

Không thêm cột vào index: số lượt đang hoãn là số đơn chưa ngã ngũ, nhỏ, lọc trên dòng heap rẻ hơn làm index to ra.
