# 12 — Mở rộng: kịch bản "Drop" / Flash sale

| | |
|---|---|
| **Đọc trước** | [G9.01 Scale](file:///D:/LearningSE/Lessons/gd9-system-design/01-scale.md), [G9.02 Replication/Sharding](file:///D:/LearningSE/Lessons/gd9-system-design/02-replication-sharding.md), [G9.03 CAP](file:///D:/LearningSE/Lessons/gd9-system-design/03-cap-consistency.md), [G9.04 Rate limiting](file:///D:/LearningSE/Lessons/gd9-system-design/04-rate-limiting-resilience.md), [G9.05 Saga/Outbox/CQRS](file:///D:/LearningSE/Lessons/gd9-system-design/05-pattern-phan-tan.md), [G9.06 Ước lượng](file:///D:/LearningSE/Lessons/gd9-system-design/06-uoc-luong-luyen-de.md) |
| **Mốc** | M8 |

Website thật có "Shop the latest drops": sản phẩm giới hạn (collab) mở bán đúng giờ, hàng chục nghìn người truy cập cùng lúc để mua vài trăm đôi. Đây là bài system design kinh điển và là điểm nhấn portfolio.

## 1. Ước lượng (back-of-the-envelope)

| Giả định | Giá trị |
|---|---|
| Người chờ lúc mở bán | 20.000 |
| Số đôi | 500 (≈ 10 size × 50) |
| Mỗi người refresh/bấm mua | ~3 request / 10 s trong 2 phút đầu |
| Đỉnh | 20.000 × 0.3 ≈ **6.000 RPS** đọc trang + mua |
| Ghi thành công | Tối đa 500 đơn |

→ 99% request sẽ **không** mua được. Mục tiêu thiết kế: **từ chối rẻ và công bằng**, bảo vệ DB khỏi 6.000 RPS ghi.

## 2. Vấn đề nếu không làm gì

- 6.000 request cùng `UPDATE stock_item … WHERE sku_id = X` → **hot row**: mọi transaction xếp hàng chờ row lock, connection pool cạn, toàn site (kể cả trang không liên quan) sập.
- Bot gửi nhanh hơn người → không công bằng.
- Người dùng refresh liên tục → khuếch đại tải.

## 3. Kiến trúc đề xuất

```mermaid
flowchart LR
  U((Users)) --> CDN[CDN<br/>PDP drop tĩnh, đếm ngược client]
  U --> RL[Rate limiter<br/>Redis token bucket / IP + user]
  RL --> Q[Virtual waiting room<br/>Redis ZSET theo thời điểm vào]
  Q -->|cấp vé mua - token có hạn 2'| BUY[POST /drops/:id/purchase]
  BUY --> RS[Redis stock counter<br/>Lua: check limit + DECR]
  RS -->|thành công| OUT[(Outbox / queue)]
  OUT --> W[Worker tạo Order + reserve DB<br/>tốc độ có kiểm soát]
  W --> PG[(PostgreSQL)]
  RS -->|hết| SOLD[Trả SOLD_OUT ngay]
```

| Thành phần | Kỹ thuật | Mục đích |
|---|---|---|
| Trang Drop | Static/ISR + CDN; đồng hồ đếm ngược dùng giờ server | Không chạm backend khi chỉ xem |
| Rate limiter | Token bucket trong Redis (Bucket4j + Redis) theo IP và userId | Cắt bot/spam, trả 429 + `Retry-After` |
| Waiting room | `ZADD drop:{id}:queue <timestamp> <userId>`; mỗi giây cấp N vé theo thứ tự | Công bằng FIFO, làm phẳng đỉnh tải |
| Purchase token | JWT ngắn hạn (2 phút) chứa `dropId`, `userId` | Chỉ người có vé mới gọi API mua |
| Bộ đếm tồn kho | Redis + **Lua script nguyên tử**: kiểm tra `limitPerCustomer`, `DECR` stock; âm thì hoàn lại | Thao tác O(1) trong bộ nhớ, không khóa DB |
| Tạo đơn bất đồng bộ | Ghi "claim" vào stream/queue; worker tạo Order + reserve DB tuần tự | DB chỉ nhận ≤ 500 lần ghi có kiểm soát |
| Thanh toán | Khách có 10 phút; quá hạn → hoàn lại suất cho người kế tiếp trong hàng đợi | — |

```lua
-- KEYS[1]=drop:{id}:stock:{sku}  KEYS[2]=drop:{id}:bought:{user}
-- ARGV[1]=qty  ARGV[2]=limitPerCustomer
local bought = tonumber(redis.call('GET', KEYS[2]) or '0')
if bought + tonumber(ARGV[1]) > tonumber(ARGV[2]) then return -2 end   -- vượt giới hạn
local left = redis.call('DECRBY', KEYS[1], ARGV[1])
if left < 0 then redis.call('INCRBY', KEYS[1], ARGV[1]); return -1 end -- hết hàng
redis.call('INCRBY', KEYS[2], ARGV[1])
return left
```

## 4. Nhất quán giữa Redis và DB

- Trước Drop: job **nạp** số lượng từ `stock_item` vào Redis và **khóa** các SKU đó khỏi kênh bán thường (`reserved = on_hand` dưới tên "drop allocation").
- Redis là **nguồn quyết định ai được mua** trong lúc Drop; DB là **nguồn sự thật cuối cùng** sau khi worker ghi.
- Redis chết giữa chừng? Redis có AOF `everysec`; tệ nhất mất ~1 s → có thể **bán thiếu** (an toàn) chứ không bán quá, vì DB vẫn kiểm tra `CHECK (on_hand - reserved >= 0)` khi worker ghi. Đánh đổi chọn **an toàn hơn sẵn sàng** (CP cho tồn kho — liên hệ [G9.03](file:///D:/LearningSE/Lessons/gd9-system-design/03-cap-consistency.md)).
- Sau Drop: đối soát (reconcile) Redis vs DB, phần chưa bán trả về kênh thường.

## 5. Scale các phần còn lại

| Phần | Cách |
|---|---|
| API | Stateless, chạy 3+ instance sau load balancer; HPA theo CPU |
| DB đọc | Read replica cho catalog/report (Spring `@Transactional(readOnly = true)` + routing datasource) |
| Connection | HikariCP pool nhỏ (≈ 10–20/instance), PgBouncer nếu nhiều instance |
| Bảo vệ hệ thống | Circuit breaker + timeout + bulkhead (Resilience4j) quanh Stripe và Redis; tách thread pool cho Drop để không ảnh hưởng mua bình thường |
| Phân mảnh (sharding) | **Không cần** ở quy mô này; ghi lại lý do trong ADR (bài tập ước lượng) |

## 6. Kiểm chứng

- `load-tests/drop.js` (k6): 20.000 VU ảo (hoặc thấp hơn theo máy), spike trong 60 s.
- Tiêu chí: 0 oversell (đối soát SQL), mỗi user ≤ limit, p95 API trả lời (kể cả 429/SOLD_OUT) < 500 ms, trang thường vẫn hoạt động trong lúc Drop.
- Viết kết quả vào `docs/perf/drop-loadtest-<ngày>.md` kèm biểu đồ Grafana — đây là tài liệu rất giá trị khi phỏng vấn.
