# 11 — Giám sát và độ tin cậy

| | |
|---|---|
| **Đọc trước** | [G7.01 Logging](file:///D:/LearningSE/Lessons/gd7-giam-sat/01-logging.md), [G7.02 Metrics & tracing](file:///D:/LearningSE/Lessons/gd7-giam-sat/02-metrics-tracing.md), [G7.03 Health & alerting](file:///D:/LearningSE/Lessons/gd7-giam-sat/03-health-alerting.md), [G7.04 SLO](file:///D:/LearningSE/Lessons/gd7-giam-sat/04-slo.md), [G7.05 Sự cố & postmortem](file:///D:/LearningSE/Lessons/gd7-giam-sat/05-su-co-postmortem.md) |

## 1. Logging

- Định dạng **JSON** ở staging/prod, dạng đọc được ở local. Dùng structured logging có sẵn của Spring Boot, bật bằng biến `LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash` (INF-11): cùng một image, không cần profile riêng hay thư viện thêm.
- Mỗi dòng log có: `@timestamp`, `level`, `logger_name`, `message`, `requestId` (log trong một request và việc nền của nó). Chưa có: `traceId`, `spanId` (§3), `userId` (nếu có, **không** email).
- Filter gán `requestId` vào MDC, trả về header `X-Request-Id` (NFR-OBS-01).
- Mức log: `INFO` cho sự kiện nghiệp vụ (`order.placed orderNumber=… total=…`), `WARN` cho lỗi nghiệp vụ có thể xảy ra (hết hàng), `ERROR` chỉ cho lỗi cần người xử lý.
- **Không log**: mật khẩu, token, số thẻ, địa chỉ đầy đủ, body request checkout.

## 2. Metrics (Micrometer → Prometheus → Grafana)

Đã có từ INF-11: `/actuator/prometheus` với mọi dòng ghi "có sẵn" trong bảng (trừ Redis), và hai số đo của outbox (EVT-02). Chưa có: các số đo nghiệp vụ còn lại, và Prometheus, Grafana để lưu và vẽ (M8). Cách xem ở staging: [runbook §7.3](runbooks/staging.md#73-tìm-nguyên-nhân).

| Metric | Loại | Dùng cho |
|---|---|---|
| `http_server_requests_seconds` (có sẵn) | Histogram, 8 mốc từ 50 ms tới 5 s, có mốc 300 ms của §5 (`application.yml`) | Latency p95/p99 theo route, tỉ lệ lỗi |
| `orders_placed_total{payment_method}` | Counter | Doanh số, phát hiện tụt đột ngột |
| `orders_paid_total`, `orders_expired_total` | Counter | Tỉ lệ chuyển đổi thanh toán |
| `inventory_reserve_failures_total{reason}` | Counter | Hết hàng / xung đột |
| `checkout_duration_seconds` | Timer | Thời gian xử lý đặt hàng |
| `webhook_events_total{type,result}` | Counter | Webhook lỗi |
| `outbox_lag_seconds` (EVT-02) | Gauge | Sự kiện chờ lâu nhất trong outbox đã chờ bao lâu. Bình thường gần 0; tăng mãi là RabbitMQ tắt |
| `events_failed_total{consumer}` (EVT-02) | Counter | Sự kiện hỏng 5 lần, đã vào queue lỗi của bên nhận đó |
| `cache_gets_total{result=hit|miss}` | Counter | Hiệu quả cache |
| JVM, HikariCP pool, Redis | Có sẵn | Tài nguyên |

Dashboard Grafana tối thiểu: **RED** (Rate, Errors, Duration) cho API, **Business** (đơn/phút, doanh thu, tỉ lệ thanh toán), **Resources** (CPU, heap, DB connections).

## 3. Tracing (⏳ M8)

Chưa có; hiện lần theo một request bằng `requestId` trong log.

OpenTelemetry (Micrometer Tracing bridge) → Jaeger/Tempo ở local; trên cloud có thể dùng Grafana Cloud free tier. Trace một request checkout thấy được: controller → reserve (SQL) → insert order → gọi Stripe (HTTP client span).

## 4. Health check

| Endpoint | Ý nghĩa | Gồm |
|---|---|---|
| `/actuator/health/liveness` | Process còn sống | Không kiểm tra phụ thuộc ngoài |
| `/actuator/health/readiness` | Nhận traffic được chưa | DB (Redis khi có, M7). Ra internet sau basic auth cho dịch vụ uptime |
| `/actuator/prometheus` | Metrics | Chỉ mở trong mạng nội bộ: app không đòi đăng nhập, nginx không chuyển đường này |

Docker chỉ hỏi liveness: mất DB thì khởi động lại app không sửa được gì. **Tắt êm** (INF-11): nhận SIGTERM thì app ngừng nhận request mới, làm nốt request đang chạy (tối đa 20 giây), rồi việc `@Async` (tối đa 10 giây); Docker chờ 40 giây trước khi giết.

## 5. SLO

| SLI | SLO (30 ngày) | Error budget |
|---|---|---|
| Tỉ lệ request API thành công (không tính 4xx) | 99.5% | ~3.6 giờ |
| p95 latency GET catalog | < 300 ms trong 99% khoảng 5 phút | — |
| Tỉ lệ webhook xử lý thành công trong 5 phút | 99.9% | — |
| Oversell | 0 | Không có budget |

**Alert** (⏳ M8; hiện chỉ có UptimeRobot hỏi `readiness` 5 phút một lần). Theo burn rate, không alert theo từng lỗi lẻ:
- Error rate 5xx > 2% trong 5 phút → cảnh báo.
- `orders_placed_total` = 0 trong 30 phút giờ cao điểm → cảnh báo (có thể checkout hỏng).
- `outbox_lag_seconds` > 300, hoặc `events_failed_total` tăng → cảnh báo ([runbook](runbooks/staging.md#sự-kiện-giao-không-được)).
- Kênh: email / Discord webhook.

## 6. Runbook mẫu

**RB-01: Khách báo "thanh toán xong nhưng đơn vẫn chờ thanh toán"**
1. Tìm đơn theo `orderNumber`, lấy `provider_ref` (`pi_…`) trong `payment.payment_attempt`.
2. Kiểm tra log `webhook` theo `pi_…` đó → có nhận event không?
3. Không nhận: kiểm tra Stripe Dashboard → Webhooks → lần gửi lỗi; gửi lại (Resend).
4. Nhận nhưng lỗi: xem stack trace theo `requestId`, sửa, rồi gửi lại event (xử lý idempotent nên an toàn).
5. Reservation đã hết hạn trước khi webhook tới → hệ thống đã tự hoàn tiền (log `payment.late`, `payment.late.refunded`, `Payment` `REFUNDED`, ADR-0010); kiểm tra refund trên Stripe Dashboard, gửi email xin lỗi. Ghi postmortem nếu lặp lại.

**RB-02: Đột biến 5xx sau deploy** → rollback về image trước (mục 6 của [10](10-devops.md)), rồi điều tra.

## 7. Postmortem

Mẫu không đổ lỗi (blameless): Tóm tắt · Ảnh hưởng (bao nhiêu đơn/khách, bao lâu) · Dòng thời gian · Nguyên nhân gốc (5 Whys) · Cái gì làm tốt · Hành động (có người chịu trách nhiệm, hạn). Lưu tại `docs/postmortems/YYYY-MM-DD-<tên>.md`. Có thể **tự gây sự cố** (tắt Redis, làm chậm DB) để luyện.
