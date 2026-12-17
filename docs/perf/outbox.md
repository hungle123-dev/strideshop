# Outbox: index, tốc độ đặt đơn, và `kill -9` (EVT-01)

| | |
|---|---|
| **Câu hỏi** | (1) Vòng giao hỏi outbox ít nhất mỗi giây, có cần index không? (2) Ghi thêm outbox và câu trả lời `Idempotency-Key` trong transaction đặt đơn có làm đặt đơn chậm đi quá 20% không? (3) App bị giết ngay sau khi đơn commit thì việc còn lại có được làm không? |
| **Kết luận** | (1) Cần: từ 21–31 ms và 9.527 buffer xuống khoảng 0,1 ms và 4 buffer. (2) Không: p95 tăng khoảng 6%, nằm trong mức nhiễu giữa các lượt. (3) Có, bản cũ thì mất |
| **Môi trường** | Windows 11, JDK 26, PostgreSQL 16 (Docker), k6 2.4.0 chạy trong Docker, cùng một máy. 2026-12-17 |

## 1. Index `ix_outbox_event_due`

`(next_attempt_at) WHERE published_at IS NULL AND failed_at IS NULL` (V29). Dữ liệu tự sinh trong schema tạm: 200.000 sự kiện đã giao (7 ngày, khoảng 20 sự kiện một phút) và 20 sự kiện đang chờ. SQL: [outbox.sql](outbox.sql), câu của `OutboxStore.lockNextDue`, ép generic plan như prepared statement của JDBC. Chạy hai lần.

| | Kế hoạch | Thời gian | Buffer |
|---|---|---|---|
| Trước, 20 sự kiện chờ | `Seq Scan` (loại 200.000 dòng) → `Sort` | 21,1 và 31,2 ms | 9.527 |
| Sau, 20 sự kiện chờ | `Index Scan using ix_outbox_event_due` | 0,11 và 0,09 ms | 4 |
| Sau, không có gì chờ | `Index Scan using ix_outbox_event_due` | 0,21 và 0,03 ms | 4 |

Index chỉ chứa dòng đang chờ nên nặng 16 kB, trong khi bảng nặng 74 MB. Không có index thì mỗi sự kiện được giao là một lần quét cả bảng.

```bash
docker exec -i strideshop-postgres-1 psql -U app -d strideshop -q < docs/perf/outbox.sql
```

## 2. Đặt đơn ở 20 đơn/giây

`load-tests/checkout.js`, 60 giây mỗi lượt sau 15 giây làm nóng. Bản trước EVT-01 và bản có outbox chạy xen kẽ, mỗi bản một DB riêng vừa seed. Mọi lượt 0 lỗi. Thời gian của riêng request đặt đơn:

| Lượt | p50 trước → sau | p95 trước → sau | p99 trước → sau |
|---|---|---|---|
| 1 | 47,6 → 46,7 ms | 140,4 → 103,0 ms | 591,3 → 135,2 ms |
| 2 | 37,7 → 43,1 ms | 87,7 → 102,1 ms | 135,8 → 136,0 ms |
| 3 | 38,3 → 40,3 ms | 96,3 → 93,7 ms | 142,1 → 132,3 ms |
| Trung bình lượt 2, 3 | 38,0 → 41,7 ms (+10%) | 92,0 → 97,9 ms (+6%) | 139,0 → 134,1 ms |

- Lượt 1 của bản cũ là lượt đầu tiên của cả buổi đo nên bị chậm bất thường. Bỏ lượt 1 của cả hai khi tính trung bình.
- Riêng p95 dao động từ −3% tới +16% giữa lượt 2 và 3, nên chỉ kết luận được "không quá 20%", không kết luận được con số chính xác.
- **Không so thẳng với 25,4 ms của mốc M5** ([staging-k6.md](staging-k6.md)): mốc đó chạy backend trong Docker, lần này chạy thẳng trên Windows. Vì vậy mới đo lại cả bản cũ.

Sau ba lượt, ở bản mới:

- 4.505 `OrderPlacedEvent` và 975 `OrderCancelledEvent` đều đã giao, không sự kiện nào phải thử lại. Mỗi bên nhận có đúng một dấu cho mỗi sự kiện.
- 2.255 đơn COD, kho bán đúng 2.255 chiếc. Không giỏ COD nào của khách vãng lai còn hàng.
- Từ lúc ghi tới lúc giao xong thường dưới 0,1 giây. Trong phút đầu, lúc app vừa khởi động, có lần tới 2,6 giây.

## 3. `kill -9` ngay sau khi đơn commit

Khe giữa commit và lúc giao chỉ vài mili giây, nên phép thử giữ khóa dòng giỏ từ một kết nối khác: bước dọn giỏ phải đứng chờ, và JVM bị giết đúng lúc đó. Đơn COD, 2 đôi:

| | Lúc bị giết | Sau khi bật lại |
|---|---|---|
| Trước EVT-01 | Đơn `CONFIRMED_COD`, giỏ còn 2 | **Giỏ vẫn còn 2**, không có gì làm nốt |
| Có outbox | Đơn `CONFIRMED_COD`, giỏ còn 2, số bán 53. Sự kiện đang chờ; chỉ bên gửi xác nhận đã xong | Giỏ 0, số bán **55**, sự kiện đã giao. Bên đã xong không làm lại |

Gửi lại cùng `Idempotency-Key` sau khi bật lại: nhận đúng mã đơn cũ, giỏ đó vẫn chỉ có một đơn. Các điểm chết còn lại có test tự động ở `OutboxIT` và `IdempotencyIT`.
