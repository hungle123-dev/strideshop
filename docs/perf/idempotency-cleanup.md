# Job dọn `Idempotency-Key` quá 24 giờ: có cần index `created_at`? (ORD-07)

| | |
|---|---|
| **Câu hỏi** | `IdempotencyKeyCleanupJob` mỗi giờ chạy `DELETE FROM common.idempotency_key WHERE created_at < now() - 24 h` (M3 plan D-3). Bảng chỉ có khóa chính `(idempotency_key, endpoint)`. Có cần index `created_at` không? |
| **Kết luận** | **Không.** Job chạy mỗi giờ nên bảng không bao giờ giữ quá ~25 giờ key. Ở 2.000 lần đặt đơn/giờ (50.000 dòng, ~71 MB vì lưu cả response), quét cả bảng mất 12,5 ms một giờ một lần; index làm còn 1,2 ms nhưng thêm một lần ghi index cho **mọi** lần đặt đơn. Đổi 11 ms mỗi giờ lấy chi phí trên đường nóng là không đáng. Đo lại nếu lượng đơn vượt xa con số này |
| **Dữ liệu** | Tự sinh trong schema tạm `perf_idem` (xóa sau khi đo), cùng cột với bảng thật, response ~900 byte: 50.000 key trải đều 25 giờ, 2.000 key quá 24 giờ |
| **SQL đo** | [idempotency-cleanup.sql](idempotency-cleanup.sql) — `DELETE` trong `BEGIN … ROLLBACK` để đo hai lần trên cùng dữ liệu |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, cấu hình mặc định. 2026-12-12 |

Tái hiện:

```bash
docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/idempotency-cleanup.sql
```

## Kết quả

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| Không index | `Seq Scan` (loại 47.999 dòng) → `Delete` 2.001 dòng | 12,460 ms | 10.685 |
| Index `(created_at)` | `Index Scan using ix_idem_created` → `Delete` 2.002 dòng | 1,169 ms | 2.352 |

Index nặng 1,1 MB. `claim` của filter vẫn tự xóa key quá hạn của chính nó theo khóa chính, nên job chỉ dọn key không ai gửi lại.
