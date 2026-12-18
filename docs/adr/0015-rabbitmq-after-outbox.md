# ADR-0015: RabbitMQ đứng sau outbox: mỗi bên nhận một queue, thử lại bằng queue chờ, hỏng mãi thì vào queue lỗi

- Trạng thái: Accepted (2026-12-17, EVT-02)
- Ngày: 2026-12-17
- Liên quan: FR-CHK-07, M6 plan Q-2 và D-6, EVT-02, [ADR-0014](0014-transactional-outbox.md), G4.11 (message queue), G4.12 (idempotency, retry), G9.05

## Bối cảnh

- Outbox ([ADR-0014](0014-transactional-outbox.md)) bảo đảm sự kiện không mất, nhưng vòng giao tự gọi từng bên nhận, lần lượt. Một bên chậm (gửi email) làm mọi sự kiện sau đó chờ, và bên nhận phải nằm trong cùng app.
- Chủ dự án đã chọn RabbitMQ (Q-2), chủ yếu để học. Với một app như hiện nay thì outbox một mình là đủ.
- Cửa hàng phải bán được cả khi RabbitMQ tắt.

## Các lựa chọn đã cân nhắc

**Thay outbox bằng RabbitMQ**: không được. Giữa lúc đơn commit và lúc gửi lên broker vẫn có khe để mất việc. RabbitMQ đứng **sau** outbox, không thay nó.

**Chờ trước khi thử lại**, RabbitMQ không có sẵn kiểu "đợi 5 phút":

1. Bên nhận ngủ rồi thử lại: giữ luôn queue của mình, các sự kiện sau phải chờ.
2. Trả tin về đầu queue ngay (requeue): lặp hàng nghìn lần mỗi giây.
3. Plugin delayed message exchange: phải tự thêm vào image, và tin đang chờ chỉ nằm ở một máy.
4. **Queue chờ có hạn giờ (TTL)**: chỉ dùng tính năng có sẵn. Hết hạn thì RabbitMQ tự chuyển tin đi.

**Loại queue**: classic bền. Quorum queue chép tin ra nhiều máy; staging chỉ có một máy nên không được gì thêm.

## Quyết định

**Đường đi của một sự kiện:**

```
outbox ─► strideshop.events ─► events.cart-cleanup ─► bên nhận ─► ghi dấu + dọn giỏ
          (topic, khóa là              ▲         │ lỗi
           tên sự kiện)                │ hết giờ ▼
                                 events.retry.PT5S · PT30S · PT5M · PT30M
                                                 │ hỏng lần thứ 5
                                                 ▼
                                 events.cart-cleanup.failed
```

**Gửi.** Vòng giao gửi một sự kiện, **chờ RabbitMQ xác nhận** đã giữ (publisher confirm), rồi mới ghi `published_at`. Từ đây `published_at` nghĩa là "RabbitMQ đã nhận", không còn là "mọi bên nhận đã xong".

**RabbitMQ tắt không phải lỗi của sự kiện.** Vòng giao dừng, không tăng `attempts`, giây sau thử lại. Tắt cả ngày thì sự kiện chờ cả ngày trong outbox rồi đi hết.

**Nhận.** Mỗi `EventConsumer` một queue, một luồng riêng. RabbitMQ chỉ xóa tin sau khi bên nhận xong (ack), nên app chết giữa chừng thì tin được giao lại. Chặng này cũng là **ít nhất một lần**, và cùng bảng `common.processed_event` chặn việc làm trùng.

**Thử lại.** Bên nhận lỗi thì gửi bản sao vào queue chờ, rồi mới ack bản gốc. Queue chờ dùng chung cho mọi bên nhận: tin mang tên queue của bên nhận làm routing key, hết giờ RabbitMQ chuyển nó về đúng queue đó. Các bên nhận khác không nhận lại.

**Hỏng mãi** (D-6): sau 5 lần, trong khoảng 36 phút, tin vào `events.<bên nhận>.failed`, kèm tên lỗi, log `ERROR` và số đo `events_failed_total`. Chuyển tin về queue cũ bằng shovel thì nó lại được đủ 5 lần ([runbook](../runbooks/staging.md#sự-kiện-giao-không-được)).

**App khởi động không cần RabbitMQ**, và `/actuator/health` không tính nó, giống máy chủ email.

## Hệ quả

- (+) Bên nhận chậm hay lỗi không làm bên khác chờ. Thêm bên nhận ở một app khác là thêm một queue.
- (+) Outbox giữ sự kiện 7 ngày, nên RabbitMQ mất sạch dữ liệu thì vẫn gửi lại được từ outbox; bên đã làm bỏ qua nhờ dấu.
- (−) Thêm một dịch vụ phải chạy, khoảng 120 MB RAM lúc rảnh, trần 384 MB ở staging.
- (−) Hai nơi phải xem khi có sự cố: outbox (chưa gửi được) và queue lỗi (gửi rồi, làm không được).
- (−) Lỗi DB kéo dài hơn 36 phút trong lúc app và RabbitMQ vẫn chạy thì tin đang nhận sẽ vào queue lỗi, phải có người chuyển về.
- (−) Queue và binding nằm lại trên RabbitMQ. Bỏ hay đổi tên một bên nhận thì phải xóa queue cũ, không thì tin dồn mãi ở đó.
- (−) Vẫn không hứa thứ tự, như ADR-0014.
- Xem lại khi: có nhiều máy chủ (quorum queue), hoặc cần đọc lại cả dòng sự kiện cũ (Kafka).
