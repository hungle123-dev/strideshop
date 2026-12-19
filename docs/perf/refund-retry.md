# Job hoàn tiền tìm khoản còn nợ: đo trước/sau index (ORD-09)

| | |
|---|---|
| **Câu hỏi** | Job hoàn tiền ([ADR-0013](../adr/0013-refund-on-cancel.md)) chạy mỗi phút, tìm các thanh toán `PAID` đã yêu cầu hoàn mà cổng chưa hoàn xong. Lúc nào cũng chỉ có vài khoản như vậy, giữa tất cả thanh toán từ trước tới giờ. Cần index không? |
| **Kết luận** | Cần: `ix_payment_refund_pending (refund_requested_at) WHERE status = 'PAID' AND refund_requested_at IS NOT NULL` (V19). Từ 19,4 ms và 8.696 buffer (quét cả bảng) xuống 0,57 ms và 3 buffer. Khi không còn khoản nào nợ, đây là trường hợp thường gặp nhất: 0,1 ms. Index 16 kB |
| **Dữ liệu** | Tự sinh trong schema tạm `perf_refund` (xóa sau khi đo), cột như bảng thật: 500.000 thanh toán (~1 năm, 1 đơn thẻ/phút), 3/4 `PAID`, 1/5 `CLOSED`, 1/20 `REFUNDED` (đã hoàn, `refund_requested_at` vẫn giữ). Cộng 20 khoản còn nợ |
| **SQL đo** | [refund-retry.sql](refund-retry.sql): câu của `PendingRefundsJdbcAdapter`, ép generic plan (`plan_cache_mode = force_generic_plan`) như prepared statement của JDBC |
| **Môi trường** | PostgreSQL 16 (Docker Compose, cổng 55432), Windows 11, cấu hình mặc định. 2026-12-15 |

Tái hiện:

```bash
docker compose -f infra/docker/docker-compose.yml up -d
docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/refund-retry.sql
```

## Kết quả

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| Trước, 20 khoản nợ | `Parallel Seq Scan` (loại 500.000 dòng) → `Sort` | 19,412 ms | 8.696 |
| Sau, 20 khoản nợ | `Index Scan using ix_payment_refund_pending` | 0,571 ms | 3 |
| Sau, không khoản nào nợ | `Index Scan using ix_payment_refund_pending` | 0,115 ms | 4 |

- **Vì sao là index một phần**: vị từ của index khớp đúng điều kiện của job. Khoản đã hoàn (`REFUNDED`) và thanh toán không ai yêu cầu hoàn đều không nằm trong index, nên index chỉ chứa các khoản đang nợ: vài dòng, 16 kB, không lớn dần theo năm như bảng.
- **Vì sao index trên `refund_requested_at`**: job lấy khoản nợ lâu nhất trước. Thứ tự đã có sẵn trong index nên không cần bước `Sort`.
- **Trước khi có index**, mỗi phút job quét cả bảng thanh toán dù không có gì để làm. Bảng càng lớn thì càng chậm và càng chiếm I/O của những câu truy vấn khác.

## PAY-01: thêm điều kiện lùi (2026-12-20)

Câu của job thêm `AND (refund_retry_after IS NULL OR refund_retry_after <= :now)` (V33, TD-23). Đo lại bằng [refund-retry-backoff.sql](refund-retry-backoff.sql): cùng 500.000 thanh toán, cộng 60 khoản hỏng đã hẹn sang ngày mai và 1 khoản tới hạn nằm sau chúng. PostgreSQL 16 trong container tạm, generic plan.

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| 60 khoản đã hẹn, 1 khoản tới hạn | `Index Scan using ix_payment_refund_pending`, `Filter` loại 60 dòng | 0,035 ms | 3 |
| Không khoản nào nợ | Như trên | 0,023 ms | 4 |

- **Không cần index mới**: điều kiện lùi chỉ lọc trên các dòng mà index một phần đã thu hẹp (các khoản đang nợ), không trên cả bảng. Câu trả về đúng khoản tới hạn dù 60 khoản hỏng đứng trước nó.
- Bảng `late_refund` cũng lọc thêm `retry_after`; bảng chỉ chứa khoản đang nợ nên vẫn không cần index.

