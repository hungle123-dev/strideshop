# ADR-0014: Phản ứng phụ đi qua outbox trong PostgreSQL: ít nhất một lần, bên nhận tự chặn trùng

- Trạng thái: Accepted (2026-12-17, EVT-01). Phần "bỏ hàng đã mua khỏi giỏ" superseded by [0016](0016-cart-leaves-at-order.md): việc đó giờ cùng transaction với đơn
- Ngày: 2026-12-17
- Liên quan: FR-CHK-05, FR-CHK-07, BD-13, M6 plan D-1 đến D-5, TD-02, TD-14, TD-16, [ADR-0012](0012-payment-module.md), [ADR-0013](0013-refund-on-cancel.md), G9.05 (outbox), G4.11 (message queue), G4.12 (idempotency)

## Bối cảnh

- Đơn commit xong thì còn việc phụ: bỏ hàng đã mua khỏi giỏ, gửi xác nhận, cộng số bán. Lỗi ở đó không được làm hỏng đơn, nên chúng chạy **sau** commit.
- Trước EVT-01, chúng chạy `@Async` trong bộ nhớ. App tắt giữa lúc đơn commit và lúc chạy xong thì việc mất, không dấu vết (TD-02).
- Dọn giỏ và gửi xác nhận nằm chung một listener: giỏ lỗi thì khách không nhận xác nhận (TD-16).
- Không có cách làm hai hệ thống (DB và email, DB và broker) cùng commit. Gửi trước commit thì có thể báo một đơn không tồn tại; gửi sau commit thì có thể chết ở giữa.

## Các lựa chọn đã cân nhắc

1. **Giữ `@Async`, chờ việc dở khi tắt app**: chỉ giúp khi tắt êm, không giúp khi app bị giết hay máy chết. REV-03 đã thử và bỏ vì JPA đóng trước executor.
2. **Gửi thẳng vào RabbitMQ sau commit**: vẫn còn khe giữa commit và lúc gửi. Broker không thay được outbox.
3. **Spring Modulith event publication registry**: cùng ý tưởng, có sẵn. Bị loại vì mục tiêu là tự hiểu cơ chế ([04 §4](../04-architecture.md)).
4. **Đọc WAL (Debezium)**: không phải hỏi bảng liên tục, nhưng thêm Kafka Connect và một dịch vụ phải trông, quá lớn cho một app.
5. **Bảng outbox ghi cùng transaction với đơn, một vòng lặp đọc ra và giao**.

## Quyết định

Chọn (5).

**Ghi.** `DomainEventPublisher` làm hai việc trong transaction đang chạy: phát cho listener đồng bộ (như cũ, ADR-0012), và thêm một dòng `common.outbox_event` nếu sự kiện có bên nhận. Đơn và sự kiện cùng có hoặc cùng không. Service nghiệp vụ không đổi cách phát sự kiện.

**Chỉ phản ứng phụ** đi đường này (D-1). `PaymentSucceededEvent` → đơn `PAID` vẫn đồng bộ, vì tiền và đơn không được lệch nhau dù chỉ một giây. Nợ hoàn tiền vẫn ở cột `refund_requested_at` (ADR-0013): nó phải thử lại tới khi hoàn xong, không được bỏ cuộc sau vài lần.

**Giao** (`OutboxRelay`), mỗi sự kiện một transaction:

1. Khóa một dòng tới hạn bằng `FOR UPDATE SKIP LOCKED`.
2. Giao cho từng bên nhận, mỗi bên một transaction riêng. Bên này lỗi thì bên kia vẫn xong.
3. Mọi bên xong thì ghi `published_at`. Có bên lỗi thì hẹn lại.

**Ít nhất một lần.** Bước 3 đứng sau bước 2, nên app chết ở đâu cũng không mất việc:

| App chết | Bật lại thì |
|---|---|
| Trước khi đơn commit | Không có đơn, không có sự kiện |
| Sau commit, chưa giao | Dòng vẫn chờ, được giao |
| Bên nhận 1 xong, bên nhận 2 chưa | Giao lại cả hai; bên 1 thấy dấu của mình, bỏ qua |
| Cả hai xong, chưa ghi `published_at` | Giao lại, cả hai bỏ qua |

Đổi thứ tự (ghi `published_at` trước, làm sau) thì thành "nhiều nhất một lần": chết ở giữa là mất việc. Không có thứ tự nào cho "đúng một lần".

**Bên nhận tự chặn trùng** (D-4). Nó ghi (`consumer`, `event_id`) vào `common.processed_event` **cùng transaction** với việc nó làm. Việc trong DB vì vậy có tác dụng đúng một lần. Email nằm ngoài DB: gửi xong mà chết trước khi commit dấu thì khách nhận hai thư. SMTP không có cách tránh, chấp nhận.

*Bổ sung NOTI-01 (2026-12-20, review A-2)*: bên nhận làm việc ngoài DB (`worksOutsideDatabase()`) không chạy trong transaction. Nếu chạy trong transaction như bên nhận DB, mỗi email chậm giữ một kết nối DB suốt lúc chờ SMTP: 10 email chậm 10 giây là hết pool, khách không đặt được đơn. Thứ tự cho loại này: xem dấu → gửi → ghi dấu bằng transaction ngắn. Vẫn là ít nhất một lần, cửa sổ gửi trùng như trên. Email được chọn theo chính sự kiện (D-5), không theo trạng thái đơn lúc giao.

**Nhanh.** Commit xong thì một lượt giao chạy ngay trên thread khác. Job mỗi giây là lưới an toàn: nhặt phần còn lại sau khi app chết và các lần thử lại.

**Mỗi instance chỉ một lượt giao một lúc.** Giao một sự kiện cần hai kết nối DB (khóa dòng outbox, và transaction của bên nhận). Mỗi đơn mở một lượt riêng thì khi đông, mọi lượt đều giữ một kết nối và chờ kết nối thứ hai, cả pool treo như REV-03.

**Lỗi** thì thử lại sau 5 giây, 30 giây, 5 phút, 30 phút; hỏng lần thứ 5 thì ghi `failed_at` và log `ERROR`, chờ người xem ([runbook §8](../runbooks/staging.md#8-khi-có-sự-cố)). Sự kiện lỗi không chặn sự kiện sau.

**Câu trả lời của `Idempotency-Key`** cũng được lưu trong transaction đặt đơn (TD-14). Cùng một ý: thứ phải có cùng đơn thì commit cùng đơn.

## Hệ quả

- (+) App bị giết ngay sau khi đơn commit thì bật lại giỏ vẫn được dọn, xác nhận vẫn được gửi. Khách gửi lại cùng key vẫn nhận đúng mã đơn.
- (+) Thêm một bên nhận là thêm một bean `EventConsumer`, không sửa bên phát.
- (+) EVT-02 chỉ thay bước giao bằng "đẩy lên RabbitMQ"; phần ghi, dấu chống trùng và lịch thử lại của outbox giữ nguyên.
- (−) Mỗi đơn ghi thêm một dòng outbox và một dấu cho mỗi bên nhận. Số đo ở [perf/outbox.md](../perf/outbox.md).
- (−) **Không hứa thứ tự** (D-5). Sự kiện phải thử lại sẽ tới sau sự kiện phát sau nó. Nếu "hủy" được đếm trước "đã trả", số bán có thể lệch vài đôi; nó chỉ dùng để xếp hạng.
- (−) Bên nhận chậm làm chậm các sự kiện sau nó trong cùng instance, và giữ một kết nối DB trong lúc chạy. Với email thật (NOTI-01) phải có timeout ngắn.
- (−) Tên lớp sự kiện và tên các trường nằm trong DB. Đổi tên thì sự kiện đang chờ không đọc được nữa: phải giữ tên cũ tới khi outbox cạn.
- Xem lại khi: một instance không giao kịp, hoặc có bên nhận nằm ngoài app.
