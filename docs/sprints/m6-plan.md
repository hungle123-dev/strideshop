# Kế hoạch M6 — Sự kiện và tìm kiếm

| | |
|---|---|
| **Mục tiêu M6** | Việc phụ sau khi đơn đổi trạng thái (email, dọn giỏ) **không bao giờ mất**, kể cả khi app tắt đúng lúc đó. Khách nhận email đơn hàng và tra cứu được đơn. Tìm được sản phẩm bằng ô tìm kiếm, gõ sai nhẹ vẫn ra, bộ lọc hiện số kết quả |
| **Lịch** | **4 sprint** × 2 tuần (Sprint 21–24). Roadmap ghi 3 sprint cho phạm vi lớn hơn nhiều; xem Q-1 |
| **Velocity dùng để lập kế hoạch** | 16 SP/sprint (M4: 69 SP, M5: 66 SP, mỗi mốc 4 sprint) |
| **Phiên bản** | `0.6.0` → tag `v0.7.0` khi xong M6 |
| **Trạng thái** | REL-07 · v0.7.0 · [Bằng chứng staging](../perf/m6-staging.md) |

## 1. Tiêu chí hoàn thành M6 (Exit criteria)

- [x] Tắt app bằng `kill -9` ngay sau khi đơn commit: bật lại thì email vẫn được gửi. Giỏ đổi cùng commit với đơn nên không còn việc phải làm nốt (REV-07, [ADR-0016](../adr/0016-cart-leaves-at-order.md)). Có test (TD-02, TD-16).
- [x] Một sự kiện tới hai lần chỉ được làm **một** lần (`sales-count`; trước REV-07 là dọn giỏ). Email có thể trùng trong trường hợp hiếm (D-4), có ghi rõ.
- [x] Sự kiện xử lý lỗi mãi không chặn các sự kiện sau, và thấy được ở một chỗ.
- [x] Khách nhận email khi đơn được xác nhận, gửi đi, giao xong, hủy (FR-CHK-07, FR-ORD-08). Staging vẫn gửi vào Mailpit.
- [x] Khách vãng lai tra cứu đơn bằng mã đơn + email, thông tin được che bớt; đoán mò không biết được đơn có tồn tại không (FR-ORD-05, BD-15).
- [x] Tìm theo tên, dòng, màu; gõ sai nhẹ vẫn ra (FR-SRCH-05). Bộ lọc hiện số kết quả (FR-SRCH-06). Gợi ý khi gõ, dưới 200 ms (FR-SRCH-07).
- [x] Danh sách có facet đạt p95 < 300 ms ở 100 RPS trên staging, đo bằng `load-tests/catalog.js` và `load-tests/search.js`.
- [x] Lời gọi Stripe có hạn tổng; job hoàn tiền biết lùi và biết dừng (TD-15, TD-23).
- [x] E2E mới xanh; CI xanh, JaCoCo ≥ 80%, PIT domain ≥ 80%; tag `v0.7.0`, CHANGELOG, retro M6.

## 2. Cần chốt đầu M6

### 2.1. Phạm vi và lựa chọn của chủ dự án

Chủ dự án đã chốt cả năm câu ngày 2026-12-17 (✅ = phương án đã chọn).

| # | Câu hỏi | Đã chốt | Phương án khác (không chọn) |
|---|---|---|---|
| Q-1 | Mọi thứ đang gắn M6 cộng lại khoảng **100 SP**, hơn 6 sprint. Chia thế nào? | ✅ **Tách hai mốc.** M6 (62 SP, 4 sprint): sự kiện, email, tra cứu đơn, tìm kiếm, wishlist, trả nợ. **M6b** "Khuyến mãi, đánh giá, trả hàng" (khoảng 45 SP, `v0.9.0`, sau mốc [AI-1](roadmap-m6b-m9.md)): mã giảm giá, review, trả hàng cả đơn, import CSV. Lý do: nhóm sau dùng email và outbox của nhóm trước, và mỗi mốc có một câu chuyện demo rõ | (a) Một mốc 6 sprint: lâu mới có bản phát hành. (b) Làm mã giảm giá trước, dời tìm kiếm: khách thấy ngay hơn, nhưng tìm kiếm là thiếu sót lớn nhất của shop hiện tại |
| Q-2 | Chuyển sự kiện đi bằng gì? | ✅ **Outbox trong PostgreSQL + RabbitMQ.** Outbox lo "không mất", RabbitMQ lo phân phối, thử lại, hàng chờ lỗi. Thành thật: với một app duy nhất thì **chỉ outbox là đủ**; RabbitMQ thêm vào vì mục tiêu học G4.11 và roadmap đã ghi. EVT-01 chạy được độc lập, nên cắt EVT-02 vẫn có kết quả | (a) Chỉ outbox, một job trong app đọc và gọi thẳng: ít thứ phải vận hành nhất, bớt 5 SP. (b) Kafka: mạnh khi nhiều hệ thống cùng đọc một dòng sự kiện, hoặc cần đọc lại. Ở đây cần giao từng việc, thử lại riêng và để riêng việc hỏng, RabbitMQ có gần như sẵn; Kafka lại thường nặng RAM hơn |
| Q-3 | Tìm kiếm bằng gì? | ✅ **PostgreSQL trước** (full-text + `pg_trgm`), sau port có sẵn của `search`. Roadmap ghi OpenSearch, nhưng [05](../05-database-design.md) cũng ghi "đo trước rồi mới chuyển". Shop có khoảng 4.300 phối màu; máy staging 4 GB còn trống khoảng 2,6 GB và OpenSearch cần 1 GB trở lên. SRCH-01 đo với dữ liệu gấp 10; không đạt ngưỡng thì mới chuyển, kèm số đo | OpenSearch ngay: học được G4.09 và đúng roadmap, nhưng phải đồng bộ index, thêm một hệ thống phải vận hành, có thể phải thuê máy lớn hơn. Cộng khoảng 8 SP |
| Q-4 | Email thật hay vẫn Mailpit ở staging? | ✅ **Vẫn Mailpit.** Dữ liệu staging là giả, gửi thật dễ làm phiền người khác | Nhà cung cấp SMTP miễn phí: phải cấu hình SPF, DKIM, DMARC. Để lúc lên production |
| Q-5 | Repo public hay private? | ✅ **Public**, sau khi quét secret toàn bộ lịch sử Git (REPO-01). Actions miễn phí với runner thường, bật được branch protection (TD-04), nhà tuyển dụng xem được | Giữ private: 2.000 phút/tháng. Ước khoảng 30 phút cho mỗi story backend ([10 §5.2](../10-devops.md#52-tiết-kiệm-phút-actions)), đủ nếu không push vụn |

Cần để ý: **tín dụng Azure hết hạn 2027-02-04** ([hướng dẫn §11](../runbooks/azure-cloudflare-guide.md#11-việc-còn-lại-và-ngày-cần-nhớ)), nằm giữa M6. Thử gia hạn khoảng 2027-01-20; không được thì phải dời staging trước hạn.

### 2.2. Quyết định kỹ thuật

Đề xuất, đánh dấu ✅ khi chốt ở đầu story tương ứng.

| # | Câu hỏi | Đề xuất | Ghi ở |
|---|---|---|---|
| D-1 | Sự kiện nào qua outbox? | ✅ Chỉ **phản ứng phụ**: email, dọn giỏ (REV-07: dọn giỏ chuyển vào transaction đặt đơn, ADR-0016). `PaymentSucceededEvent` → đơn `PAID` vẫn đồng bộ trong cùng transaction ([ADR-0012](../adr/0012-payment-module.md)): tiền và đơn không được lệch nhau | ADR-0014 |
| D-2 | Ghi outbox ở đâu? | ✅ Cùng transaction với aggregate, sau `DomainEventPublisher`. Service nghiệp vụ không đổi dòng nào: `SpringDomainEventPublisher` thêm đường ghi bảng `outbox_event` | ADR-0014, 05 |
| D-3 | Job đọc outbox thế nào? | ✅ Lấy **từng sự kiện** (đề xuất ban đầu: từng lô) bằng `FOR UPDATE SKIP LOCKED`, gửi xong mới đánh dấu: một sự kiện lỗi không kéo cả lô lùi lại. Chạy ngay sau commit, job mỗi giây là lưới an toàn. Chết giữa chừng thì gửi lại: **ít nhất một lần**, không phải đúng một lần | ADR-0014 |
| D-4 | Nhận trùng thì sao? | ✅ Bên nhận ghi `event_id` đã xử lý cùng transaction với việc nó làm. Dọn giỏ: đúng một lần. Email: bên nhận "việc bên ngoài" (`worksOutsideDatabase`, NOTI-01, review A-2) gửi **ngoài** transaction rồi mới ghi dấu; gửi xong mà chết trước khi ghi thì gửi lại một lần; SMTP không có cách tránh, chấp nhận | ADR-0014 |
| D-5 | Thứ tự sự kiện | ✅ Không hứa thứ tự. Email nào, mã vận đơn, có hoàn tiền không: lấy từ chính sự kiện, không từ trạng thái đơn lúc giao. Phần không đổi sau khi đặt (hàng, tiền, email nhận) đọc từ đơn, để sự kiện khỏi phình (NOTI-01) | ADR-0014 |
| D-6 | Lỗi mãi | ✅ Thử 5 lần, lùi dần (5 giây, 30 giây, 5 phút, 30 phút), rồi vào hàng chờ lỗi riêng của bên nhận. Có số đo và cách chạy lại ở runbook. RabbitMQ tắt thì không tính là lần hỏng | ADR-0015, 11, runbook |
| D-7 | Email nằm ở đâu? | ✅ Module `notification` ([ADR-0011](../adr/0011-bounded-contexts.md)), không phải bounded context. Nghe sự kiện của `ordering`, có mẫu email riêng. `OrderNotificationPort` (ghi log) bỏ đi | 04, 14 |
| D-8 | Chống dò đơn ở tra cứu | ✅ Sai mã hay sai email đều trả cùng một 404. nginx giới hạn 10 lần/phút mỗi IP (cụm 5), như đăng nhập (REV-08); kết quả vẫn che tên, số điện thoại, địa chỉ, email và không cho thao tác gì | 08 |
| D-9 | Facet đếm thế nào? | ✅ Đếm của một bộ lọc **bỏ qua chính nó**, giữ các bộ lọc khác: chọn "Đen" rồi vẫn thấy "Trắng (12)". Một câu SQL, một lượt qua các dòng khớp, trên chỉ mục `search.listing` (SRCH-02) | 06, ADR-0017 |
| D-10 | Tiếng Việt không dấu | ✅ Gõ "giay chay bo" phải ra "Giày chạy bộ": dùng `unaccent`, cả lúc lập index lẫn lúc tìm (hàm `search.fold`, V34) | ADR-0017 |

## 3. Tổng quan

| Sprint | Mục tiêu | Story | SP |
|---|---|---|---|
| 21 | Sự kiện không mất | REPO-01, EVT-01, EVT-02, REV-07, REV-08 | 15 + ~38 + ~13 |
| 22 | Khách được báo, tiền chắc hơn | NOTI-01, ORD-13, PAY-01 | 15 |
| 23 | Tìm được hàng | SRCH-01, SRCH-02, SRCH-03 | 16 |
| 24 | Wishlist, dọn nợ, phát hành `v0.7.0` | WEB-17, WISH-01, WEB-18, QA-05, REL-07 | 16 |

Tổng **62 SP**, cộng ~38 SP REV-07 và ~13 SP REV-08 (sửa theo review, ngoài kế hoạch ban đầu; ước lượng ở [review §7](../reviews/2026-12-18-flow-and-tech.md#7-kế-hoạch-sửa)). Sprint 22–24 dời theo; cắt gì là việc của chủ dự án (thứ tự đề xuất ở §8). Co giãn: INF-12 (2 SP), CAT-09 (3 SP).

```
REPO-01 (độc lập, nên làm đầu tiên)
EVT-01 (outbox) ─► EVT-02 (RabbitMQ) ─► NOTI-01 (email) ─► ORD-13 (tra cứu đơn) ─┐
PAY-01 (độc lập)                                                                 ├─► QA-05 ─► REL-07
SRCH-01 (đo, chốt) ─► SRCH-02 (tìm, facet API) ─► SRCH-03 (gợi ý) ─► WEB-17 ─────┤
WISH-01, WEB-18 (độc lập) ───────────────────────────────────────────────────────┘
```

Khác với roadmap và SRS:

| Thay đổi | Lý do |
|---|---|
| Mã giảm giá (FR-PROMO-*, FR-CART-07, TD-05), review (FR-REV-02, 03), trả hàng (FR-ORD-10), import CSV (FR-ADM-03), FR-CAT-10 → M6b | Q-1 |
| OpenSearch → chỉ khi số đo ở SRCH-01 không đạt | Q-3 |
| Thêm PAY-01 | TD-15, TD-19, TD-23 là phần co giãn M5 chưa làm |

---

## 4. Sprint 21 — "Sự kiện không mất"

### REPO-01 — Chuyển repo sang public (2 SP)

- Q-5. Quét secret **toàn bộ lịch sử Git** (gitleaks), mọi nhánh, tag và log Actions. Tìm thấy thì thay key trước, rồi mới tính chuyện sửa lịch sử.
- Đọc lại runbook, hướng dẫn Azure: bỏ thứ không nên công khai.
- Public xong: bật branch protection (bắt buộc PR, check xanh) và đóng TD-04. Check bắt buộc thì phải bỏ lọc `paths` ở PR ([10 §1](../10-devops.md)).
- Acceptance: gitleaks sạch hoặc mọi kết quả có giải thích; push thẳng vào `main` bị GitHub từ chối. **Chủ dự án tự bấm đổi sang public.**

> **Xong** ✅ (2026-12-19). Quét bằng gitleaks 8.30.1 trên bản mirror, gồm cả `refs/pull/*` vì code của PR đã đóng vẫn xem được. **Không có secret thật**:
>
> | Quét gì | Kết quả | Giải thích |
> |---|---|---|
> | Lịch sử Git: 251 commit, mọi nhánh, tag, PR | 9 | Test và ví dụ: PEM ghép từ khóa sinh lúc chạy (`JwtKeyTest`), key giả ở test Stripe và thanh toán giả, `Idempotency-Key` mẫu ở docs/06 |
> | Log của 417 lần chạy Actions | 445 | UUID trong log test: `Idempotency-Key`, mã tài khoản. Job deploy in ID tenant, subscription, client của Azure: là định danh, không phải mật khẩu; OIDC chỉ nhận token của `main` |
> | Artifact còn hạn (432) | 451 | Cùng các UUID trên, và JWT, refresh token của E2E trên DB tạm |
> | Nội dung PR, comment, release | 0 | |
>
> Quét lại ngày 2026-12-19 trên bản mirror mới (250 commit, 260 ref) và thư mục làm việc trước khi đổi: vẫn đúng 9 kết quả trên, thêm `client_secret` giả trong test Stripe. Repo public từ 2026-12-19; branch protection của `main` bật theo [10 §1](../10-devops.md#1-quy-trình-git), TD-04 đóng.

### EVT-01 — Transactional outbox (8 SP)

- D-1..D-5, ADR-0014. Bảng `outbox_event`, ghi cùng transaction; job đọc và giao cho listener trong app. `OrderEventsListener` tách thành hai bên nhận độc lập: dọn giỏ, gửi xác nhận (TD-16).
- TD-14: đánh dấu `Idempotency-Key` xong cùng transaction với đơn.
- Job dọn sự kiện đã gửi quá 7 ngày.
- *Cốt lõi*: chủ dự án tự giải thích lại được vì sao là "ít nhất một lần".
- Acceptance (test): rollback đơn → không có sự kiện; chết sau commit → chạy lại vẫn xử lý; hai job cùng chạy → không xử lý trùng; một bên nhận lỗi không chặn bên kia; đặt đơn ở 20 RPS không chậm hơn mốc M5 quá 20%.
- **Kết quả** ✅ (2026-12-17): `V29__outbox.sql`, `common/messaging/outbox`, ba bên nhận ở `ordering/infrastructure/event` (dọn giỏ, xác nhận, số bán); TD-02, TD-14, TD-16 đã trả. Mọi acceptance có test (`OutboxIT`, `OutboxRelayTest`, `IdempotencyIT`). `kill -9` thật: bật lại thì giỏ được dọn, số bán cộng đúng một lần; bản cũ thì mất. Đặt đơn ở 20 RPS: p95 tăng khoảng 6% so với bản cũ đo cùng buổi ([perf/outbox.md](../perf/outbox.md)). Xác nhận đơn vẫn là ghi log tới NOTI-01. Số lần thử lại và `failed_at` của D-6 đã có; số đo thì ở EVT-02.

### EVT-02 — RabbitMQ (5 SP)

- Q-2. Job outbox đẩy lên exchange, chờ broker xác nhận rồi mới đánh dấu; mỗi bên nhận một queue, thử lại lùi dần, hàng chờ lỗi (D-6).
- Thêm vào compose dev, staging và E2E, giới hạn RAM. Test bằng Testcontainers.
- Acceptance: tắt broker, đặt 10 đơn, bật lại → đủ 10 email, đặt đơn không bị ảnh hưởng; sự kiện hỏng vào hàng chờ lỗi và chạy lại được theo runbook.
- **Kết quả** ✅ (2026-12-17): [ADR-0015](../adr/0015-rabbitmq-after-outbox.md). Outbox gửi lên `strideshop.events` và chờ broker xác nhận; mỗi bên nhận một queue, queue chờ 5 giây tới 30 phút, queue `.failed` riêng. Acceptance đã thử cả bằng test (`OutboxIT`) lẫn app thật ([perf/outbox.md §4](../perf/outbox.md#4-rabbitmq-evt-02)); "10 email" hiện là 10 dòng log xác nhận, email thật ở NOTI-01. Số đo `outbox_lag_seconds`, `events_failed_total`. **Còn lại trên staging**: thêm `RABBITMQ_PASSWORD` và chép compose mới ([runbook §4](../runbooks/staging.md#thêm-rabbitmq-vào-máy-chủ-đã-dựng-trước-evt-02)), rồi đo lại k6 cùng lúc phát hành.

### REV-07 — Sửa theo review luồng và kỹ thuật (~38 SP, thêm giữa sprint)

- Theo [review 2026-12-18](../reviews/2026-12-18-flow-and-tech.md): mỗi cơ chế cho đúng một bài toán, bỏ cơ chế thừa.
- **Kết quả** ✅ (2026-12-18): [ADR-0016](../adr/0016-cart-leaves-at-order.md). Hàng rời giỏ ngay lúc đặt (COD và thẻ, cùng transaction); khóa lạc quan của giỏ là cơ chế duy nhất chống hai tab đặt trùng và bảo đảm "đơn đúng giỏ đang nhìn" (`expectedCartVersion`, `CART_CHANGED`). Bỏ BD-09, `uk_orders_pending_cart`, `uk_orders_cart_version`, cột `orders.cart_version` (V30), bốn mã lỗi, bên nhận `cart-cleanup` (queue xóa bằng `RetiredQueues`). Đơn chưa trả kết thúc thì hàng về giỏ; trang nhập thẻ có "Đổi cách thanh toán", "Hủy" (`POST /checkout/orders/{n}/cancel`). Web: đồng bộ giỏ giữa tab (`BroadcastChannel`), bản nháp checkout theo tab, checkout 2 bước, phí giao hàng lấy từ server (`GET /checkout/shipping-policy`), trang lỗi, phường/xã bắt buộc, giữ size khi đổi màu, giới hạn số lượng theo tồn (`maxQuantity`). Staff tìm đơn theo mã, email, số điện thoại. Queue chính có dead-letter, `processed_event` giữ 30 ngày. E2E-09, E2E-10. Để lại: A-2 (NOTI-01), A-6 (M7), A-7 (PAY-01).

### REV-08 — Sửa theo deep review sau REV-07 (~13 SP, thêm giữa sprint)

- Deep review toàn bộ luồng sau REV-07 (2026-12-19), cùng việc đối chiếu một review bên ngoài. Chỉ sửa chỗ sai logic hoặc làm khách bối rối; việc đã có chỗ trong kế hoạch thì để nguyên chỗ đó.

| # | Vấn đề | Sửa |
|---|---|---|
| N2a | Stripe nhận yêu cầu hoàn (`pending`) đã bị ghi là "đã hoàn"; hoàn `failed` thì gửi lại cùng khóa idempotency chỉ nhận lại câu trả lời cũ | Cổng trả `RefundOutcome` (`DONE`/`PENDING`/`FAILED`). Trước khi tạo, đọc các lần hoàn của PaymentIntent: có `succeeded` là xong, có `pending`/`requires_action` là đang chờ, đã hỏng thì tạo lần mới với khóa `refund-<pi>-<n>`, hỏng 3 lần thì dừng và ghi log lỗi. Chỉ `DONE` mới ghi `REFUNDED` |
| N2b | Tiền tới muộn (đơn đã hủy) chỉ được hoàn khi webhook còn gửi lại (~3 ngày) | Bảng `payment.late_refund` (V31) ghi khoản còn nợ ngay lúc biết; job hoàn tiền chạy cả danh sách này, hoàn xong thì xóa |
| N1 | Đặt đơn liên tục giữ hết hàng của một size (mỗi đơn giữ 15 phút), dò mật khẩu không giới hạn | nginx staging: đặt đơn 1/phút/IP (burst 3), đăng nhập, đăng ký, quên/đặt lại mật khẩu 10/phút/IP (burst 5); vượt thì 429 `TOO_MANY_REQUESTS` dạng problem+json, `Retry-After: 60`. Giới hạn theo tài khoản để M7 |
| T1, T4 | Đơn thẻ hết hạn trả, hàng lặng lẽ về giỏ; khách không biết vì sao giỏ có hàng, số lượng bị cắt cũng không ai báo | Giỏ có `restored { orderNumber, capped }` (V32), trang giỏ báo đơn nào vừa về; khách sửa giỏ thì thông báo tự mất |
| T3 | Khách vãng lai đặt rồi đăng nhập (giỏ đã gộp vào tài khoản): hàng của đơn hết hạn về giỏ khách cũ, không ai thấy | Bảng `cart.merged_cart` (V32) nhớ giỏ khách đã gộp vào tài khoản nào (giữ 30 ngày), hàng về đúng giỏ tài khoản. "Đổi cách thanh toán" mà giỏ còn món khác thì về giỏ xem trước, không mở thẳng checkout |
| T2 | App chết giữa lúc đặt: khóa idempotency kẹt `IN_PROGRESS` tới 24 giờ, khách bấm lại nhận 409 | Khóa `IN_PROGRESS` quá 2 phút được lần gửi sau lấy lại |
| T5 | Thiếu hàng chỉ biết lúc bấm Đặt hàng ở bước cuối | `/checkout/quote` kiểm tồn kho, trả 409 `INSUFFICIENT_STOCK`; web báo ngay ở bước đầu, mời về giỏ |
| T6 | Trang nhập thẻ không cho biết còn bao lâu | Đếm ngược tới `reservationExpiresAt` (tab vừa đặt đơn) |
| T7 | Hủy đơn đã giao cho đơn vị vận chuyển | Đã có: ghi chú cho nhân viên chỉ hủy khi hàng đã về kho. Không đổi |

- **Kết quả** ✅ (2026-12-19): migration V31, V32. Test mới: `StripePaymentProviderTest` (các trạng thái hoàn), `OrderCancellationIT`, `StripeWebhookIT` (hoàn còn chờ, tiền muộn hoàn sau khi webhook bỏ cuộc), `IdempotencyIT` (khóa bỏ dở), `ReservationExpiryIT` (thông báo ở giỏ, giỏ đã gộp), `CartTest`, `QuoteCheckoutServiceTest`; web: thông báo ở giỏ, đếm ngược, hướng đi của "Đổi cách thanh toán", báo thiếu hàng ở bước đầu. Rate limit thử bằng `nginx -t` và gửi request vào container nginx. PAY-01 vẫn giữ phần hạn tổng (TD-15) và lùi dần (TD-23).
- Để lại, ghi ở [13 §5](../13-roadmap-backlog.md): email của đơn thành viên lấy từ form, không từ tài khoản; đăng ký lộ email đã có (`EMAIL_TAKEN`); quên mật khẩu trả lời nhanh chậm khác nhau theo email có hay không (cả ba vào threat model M7).

## 5. Sprint 22 — "Khách được báo, tiền chắc hơn"

### NOTI-01 — Email đơn hàng (5 SP)

- FR-CHK-07, FR-ORD-08; D-7. Module `notification`. Bốn email: đã xác nhận, đã gửi (mã vận đơn), đã giao, đã hủy (có hoàn tiền không). Link tới trang đơn; không để thông tin thẻ.
- Acceptance: mỗi lần đổi trạng thái đúng một email trong Mailpit; email hiện đúng tiếng Việt; tên khách chứa HTML được escape.
- **Kết quả** ✅ (2026-12-20): module `notification` (ArchUnit), một mẫu Thymeleaf `templates/mail/order-update.html` cho cả bốn email (chỉ `th:text`, nên mọi chữ đều được escape), kèm bản chữ trơn. Bên nhận `order-email` thay `order-confirmation` (queue cũ vào `RetiredQueues`): COD xác nhận khi đặt, thẻ xác nhận khi `OrderPaidEvent`; đơn hủy chỉ báo khi đã bán, nói "sẽ được hoàn" khi có tiền phải hoàn. `OrderShippedEvent` mới mang mã vận đơn. Bên nhận "việc bên ngoài" ở outbox (review A-2): gửi ngoài transaction, gửi xong mới ghi dấu. Test: `OrderEmailIT` (đi hết outbox và RabbitMQ: mỗi lần đổi trạng thái một email, escape), `SmtpOrderMailAdapterTest` (nội dung từng email), `OrderEmailConsumerTest`, `EventDeliveryTest` (đã gửi thì không gửi lại). Còn lại: xem email thật trong Mailpit và `kill -9` ở QA-05.

### ORD-13 — Khách vãng lai tra cứu đơn (5 SP)

- FR-ORD-05, BD-15, D-8. API và trang `/orders/lookup`, link từ email và chân trang.
- Acceptance: đúng cả hai thì thấy trạng thái, hàng, tiền, số điện thoại và địa chỉ bị che; sai một trong hai → cùng một câu trả lời; đơn của tài khoản cũng theo luật này.
- **Kết quả** ✅ (2026-12-20): `POST /api/v1/orders/lookup` (không cần đăng nhập, `no-store`); nhận POST để email không nằm trong URL và log truy cập. Che: tên "T. T. Lan", số "09******67", bỏ số nhà, đường, phường; giữ quận, tỉnh. nginx `order_lookup` 10 lần/phút (D-8). Web `/orders/lookup`: điền sẵn mã từ link email, kết quả dùng lại các khối của trang đơn tài khoản, không có nút thao tác. Test: `OrderLookupIT` (cùng một 404 cho mọi cách sai), `OrderDetailViewTest`, `AccessControlIT`, `order-lookup.test.tsx`.

### PAY-01 — Gọi Stripe có hạn, hoàn tiền biết lùi (5 SP)

- TD-15: hạn tổng cho một lời gọi, tính cả thử lại; lô job dừng trước khi hết giờ khóa. TD-23: thêm thời điểm thử lại lùi dần, cho cả nợ hoàn của đơn hủy lẫn tiền về muộn (`late_refund`); phần `charge_already_refunded` đã làm ở REV-08. TD-19: bỏ `createdAt`, `updatedAt` khỏi domain `payment`.
- Acceptance: Stripe treo (WireMock) thì trả lời trong hạn; 60 khoản hỏng không chặn khoản thứ 61.
- **Kết quả** ✅ (2026-12-20): migration V33. Stripe: đọc 8 s, thử lại 1 lần, hạn tổng `worstCallTime()` = 22,5 s, in ra lúc khởi động. Job hết hạn và job hoàn tiền dừng lô sau `WORK_BUDGET` 4 phút (khóa 5 phút). Khoản hoàn chưa xong được hẹn 1 phút, 5 phút, 30 phút, 2 giờ, 6 giờ rồi mỗi ngày, từ lần thứ 6 ghi log lỗi `payment.refund.stuck`. TD-19: thời điểm ghi do `AuditEntity` đặt. Test: `RefundBackoffIT` (60 khoản hỏng, khoản 61 vẫn tới lượt), `StripePaymentProviderTest` (Stripe treo, dừng trong hạn sau 1 lần thử lại), `PaymentPropertiesTest`, `RetryPendingRefundsServiceTest`, `ExpireOverdueOrdersServiceTest`.

## 6. Sprint 23 — "Tìm được hàng"

### SRCH-01 — Đo và chốt công cụ tìm kiếm (3 SP)

- Seed 15.000 sản phẩm; đo facet và full-text bằng PostgreSQL, ghi `docs/perf/search.md`, ADR-0017.
- **Ngưỡng chốt trước khi đo**: p95 ở mức DB dưới 100 ms cho danh sách có đủ facet, dưới 50 ms cho gợi ý. Đạt thì dùng PostgreSQL; không đạt thì dừng lại, chủ dự án chọn giữa OpenSearch và giảm phạm vi.
- **Kết quả** ✅ (2026-12-20): ở 15.000 sản phẩm, tìm theo chữ 10–45 ms, gợi ý 2 ms (đạt); danh sách có facet đạt với danh mục con (75 ms) nhưng **không đạt** ở danh mục gốc (140 ms) và từ khóa một chữ rất rộng (224 ms). Ở quy mô hiện tại (1.500 sản phẩm) mọi trường hợp dưới 35 ms. Chủ dự án chọn PostgreSQL với chỉ mục riêng của `search` làm mới mỗi phút, kèm cache 60 giây cho số đếm trang không có từ khóa ([ADR-0017](../adr/0017-search-in-postgresql.md) Accepted). Số đo và cách chạy lại: [perf/search.md](../perf/search.md).

### SRCH-02 — API tìm kiếm và facet (8 SP)

- FR-SRCH-05, FR-SRCH-06; D-9, D-10. `GET /products` thêm `q` và `facets`.
- *Cốt lõi*: câu SQL đếm facet.
- Acceptance: gõ "aero runer" vẫn ra "Aero Runner"; không dấu ra như có dấu; tổng facet khớp với kết quả khi bấm vào; PLP hiện tại không đổi hành vi.
- **Kết quả** ✅ (2026-12-20): migration V34 (schema `search`: `fold`, `label`, `listing`, `word`). `GET /api/v1/products?q=` lọc theo chữ trên chỉ mục, còn trang, tổng số, giá, hết hàng vẫn đọc bảng thật như CAT-05. Facet là request riêng `GET /api/v1/products/facets` cùng tham số (bảng rủi ro §8 cho phép), nên `/products` giữ nguyên dạng trả về. Sửa lỗi gõ: mỗi từ không có trong từ điển được thay bằng tối đa 3 từ gần nhất (`pg_trgm`); không giống từ nào thì rỗng. Job `SearchIndexJob` mỗi phút chỉ ghi dòng đổi. `q` dài quá 100 ký tự → 400. Test: `SearchIT` (sửa lỗi gõ, không dấu, D-9, số facet bằng số kết quả khi bấm, làm mới bắt được đổi tên, ẩn, hết hàng, xóa; cache), `SearchIndexJobIT`, `ProductSearchIT` giữ nguyên và xanh, unit test cho criteria, `SearchTerms`, `TsQuery`, service, controller.

### SRCH-03 — Gợi ý khi gõ (5 SP)

- FR-SRCH-07. `GET /search/suggestions?q=`, tối đa 8 kết quả, từ 2 ký tự. Ô tìm kiếm ở header: chờ ngừng gõ, hủy request cũ, dùng được bằng bàn phím.
- Acceptance: p95 < 200 ms trên staging; kết quả của lần gõ cũ không đè lần mới; đúng mẫu combobox về a11y.
- **Kết quả** ✅ (2026-12-20): `GET /api/v1/search/suggestions?q=` trên chỉ mục V34 (thêm `sort_order`, `sold_count` vào `search.listing` để chọn 8 sản phẩm không cần join từng dòng sang catalog). Mọi từ là đầu từ, không dấu; mỗi sản phẩm một phối màu, bán chạy trước; kiểm lại trên bảng thật nên sản phẩm vừa ẩn không hiện. Ở 15.000 sản phẩm DB p95 ≤ 30 ms, HTTP trên máy dev p95 ≤ 47 ms ([perf/search.md](../perf/search.md) §5); **p95 trên staging đo ở QA cuối M6**. Ô tìm kiếm `SearchBox` ở header theo mẫu combobox APG: chờ ngừng gõ 250 ms, React Query hủy request cũ, ↑/↓/Enter/Esc, số gợi ý đọc qua `role="status"`; Enter khi chưa chọn gợi ý tới `/search?q=`, **trang đó làm ở WEB-17**. Test: `SearchIT` (8 ca gợi ý), `SuggestProductsServiceTest`, `SearchSuggestionControllerTest`, `search-box.test.tsx` (7 ca).

## 7. Sprint 24 — "Wishlist, dọn nợ, phát hành"

### WEB-17 — Trang kết quả tìm kiếm, số đếm ở bộ lọc (3 SP)

- `/search?q=` dùng lại khung PLP; bộ lọc hiện số lượng, giá trị 0 kết quả bị mờ; không có kết quả thì gợi ý việc làm tiếp.
- **Kết quả** ✅ (2026-12-20, kiểm tra local) — Trang tìm kiếm dùng chung `ProductListingView` với danh mục, giữ từ khóa khi đổi bộ lọc, sắp xếp hoặc phân trang. Số đếm tải độc lập với danh sách. Trên điện thoại, sheet đếm lại theo bản nháp trước khi áp dụng. `filters.test.ts` và `filter-sheet.test.tsx` kiểm tra URL, số đếm và trường hợp API đếm lỗi. Hai ca Playwright trong `e2e/tests/search.spec.ts` đã qua, gồm điều hướng bằng bàn phím, gợi ý khi trống và lọc ở chiều rộng 320 px. Số đo staging ở [perf/m6-staging.md](../perf/m6-staging.md) (danh sách kèm facet p95 156 ms); luồng tìm → lọc → wishlist ở QA-05 (E2E-12).

### WISH-01 — Wishlist (5 SP)

- FR-WISH-01, FR-WISH-02. Aggregate thứ hai trong `cart` ([ADR-0011](../adr/0011-bounded-contexts.md)). Nút tim ở thẻ và trang sản phẩm; khách vãng lai lưu ở trình duyệt, đăng nhập thì gộp.
- Acceptance: bấm hai lần nhanh không lỗi; gộp hai lần không nhân đôi; sản phẩm ngừng bán vẫn hiện nhưng không mua được.
- **Triển khai** (2026-12-20) — `Wishlist` lưu từng mã phối màu trong `cart.wishlist_item` (V35). Khách dùng `localStorage`. Khi đăng ký hoặc đăng nhập, mỗi lô tối đa 100 mã chỉ được xóa khỏi trình duyệt sau khi gộp thành công. Thành viên bấm tim trên thẻ hoặc PDP, web gửi PUT và DELETE theo thứ tự bấm. Trang `/wishlist` lấy thẻ theo lô, giữ mã ngừng bán kèm nút bỏ.
- **Kết quả** ✅ (kiểm tra local) — `WishlistIT` kiểm tra quyền theo chủ tài khoản, gộp lặp và hàng bị ẩn hoặc lưu trữ. `WishlistJdbcAdapterIT` kiểm tra hai giao dịch gộp trùng mã, gồm cả thứ tự lưu cũ. PIT riêng cho `Wishlist` phát hiện 6/6 đột biến. `wishlist.test.tsx` kiểm tra bấm liên tiếp và khôi phục sau lỗi mạng. Hai ca trong `e2e/tests/wishlist.spec.ts` đã qua, gồm đăng ký, đăng nhập lại, bấm hai lần nhanh và bỏ mã ngừng bán. Đã thử trên Chromium từ tìm “giay chay bo” đến lọc màu đen, lưu và mở lại đúng phối màu. Đã kiểm tra trang yêu thích ở chiều rộng 320 px và 1280 px.

### WEB-18 — 404 đúng mã, Lighthouse trong CI (4 SP)

- TD-09: sản phẩm, danh mục không tồn tại trả mã 404 thật. TD-27: Lighthouse CI chỉ ở PR có đổi `frontend/`, vì phút Actions (Q-5).

- **Kết quả WEB-18** · Proxy kiểm tra mã qua API thẻ và danh mục qua cây trước khi stream tài liệu. Không thêm lượt đọc cho prefetch và RSC. Ba ca Playwright production kiểm tra URL thiếu (404, noindex, giao diện shop) và hợp lệ (200). Khi API lỗi hoặc chậm quá 1,5 giây, dùng cách xử lý của trang để tránh trả nhầm 404. Lighthouse chạy trong job E2E ở PR đổi frontend, ngưỡng Performance 85 cho từng trang.

### QA-05 — E2E (3 SP)

- Đặt đơn → có email → bấm link tra cứu đơn. Tìm "giay chay bo" → lọc theo số đếm → thêm wishlist.

- **QA-05** · E2E-11 dùng Mailpit riêng và trình duyệt không có cookie mua hàng để tra cứu từ thư. E2E-12 chọn Trắng (1) từ kết quả không dấu và mở AERO2 trong danh sách yêu thích.

### REL-07 — Phát hành `v0.7.0` (1 SP)

- Như REL-06: chạy luồng demo trên staging, đo lại k6, docs/17 cho outbox và tìm kiếm, retro, tag.
- **Kết quả** ✅ (2026-12-20): tag `v0.7.0` và GitHub release. Luồng demo chạy trên staging (đơn COD → `SIGKILL` backend → khởi động lại → thư vẫn tới → mở đơn từ link → tìm "giay chay" không dấu → lọc theo số đếm). k6 trên staging: danh sách p95 105 ms, chi tiết 69 ms, danh sách kèm facet 156 ms, gợi ý 70 ms; Lighthouse trung vị PLP 86, PDP 89 ([perf/m6-staging.md](../perf/m6-staging.md)). docs/17 thêm luồng tìm kiếm và outbox; retro ở §9.

### Co giãn (5 SP, nếu kịp)

- INF-12 (2 SP) · Script kiểm kê và dọn GHCR ở [runbook staging](../runbooks/staging.md#inf-12--giữ-image-ghcr). Mặc định dry-run. Kích hoạt lịch trên máy chủ cần token có quyền package.
- CAT-09 (3 SP) · PDP báo “Sắp hết hàng” theo tồn khả dụng của phối màu. Dải liên quan giới hạn 4 mẫu cùng dòng và danh mục, không lặp sản phẩm đang xem. Kiểm tra ranh giới 5 size, 10 đôi, giữ chỗ, hết hàng và mẫu khác dòng.

**Demo cuối mốc**: đặt đơn trên staging → tắt app ngay → bật lại → email vẫn tới → bấm link xem đơn → tìm "giay chay" không dấu → lọc theo số đếm.

## 8. Rủi ro và điều chỉnh phạm vi

| Rủi ro | Xử lý |
|---|---|
| Tưởng outbox là "đúng một lần" | D-3, D-4 ghi rõ; test cho từng điểm chết |
| RabbitMQ thêm thứ phải vận hành mà lợi ích nhỏ | Q-2: EVT-01 tự đứng được. EVT-02 là thứ cắt đầu tiên |
| Máy staging 4 GB không đủ | Đặt giới hạn RAM cho RabbitMQ, đo lại k6; không chạy OpenSearch trên máy này |
| Staging mất giữa mốc vì hết tín dụng Azure | Thử gia hạn 2027-01-20, diễn tập dựng lại từ backup ở máy khác |
| Facet làm danh sách chậm | SRCH-01 chốt ngưỡng trước; trả facet bằng request riêng nếu cần |
| Hết phút Actions | Q-5; mỗi story một PR |
| Mốc tràn | Thứ tự cắt: EVT-02 → Lighthouse (WEB-18) → WISH-01. Không cắt test điểm chết của EVT-01 |

**Không làm ở M6**: khóa đăng nhập, rate limit, đăng nhập Google (M7); Prometheus, Grafana (M8); cổng thanh toán nội địa (TD-12).

## 9. Retro M6

- Sprint 21–22 đưa sự kiện vào cùng giao dịch đặt đơn. Trừ giỏ ngay giúp khách không phải đợi worker. Khi dừng backend, thư vẫn tới sau khi khởi động lại. SMTP vẫn có thể gửi trùng nếu ứng dụng chết sau khi gửi nhưng trước khi ghi dấu.
- Sprint 23–24 giữ PostgreSQL sau khi đo. Danh sách kèm facet đạt p95 156,04 ms nhưng p99 lên tới 500 ms. Theo dõi đuôi dài ở lần đo sau. Kiểm tra thư bằng trình duyệt không có cookie giúp chứng minh người mua có thể mở đơn trên máy khác.
- Lighthouse PLP lần đầu chỉ đạt 82. Sau khi giảm tải tài nguyên cạnh tranh, đo năm lượt trên cache server đã làm nóng, trung vị đạt 86. Đây là phép đo hồi quy, chưa đại diện cho INP thực địa.
- 62 SP là ước lượng trước REV-07, REV-08 và các story co giãn. Không dùng con số này làm velocity thực tế. Theo dõi quyền chạy dọn GHCR ở TD-26.

## Sau phát hành · UX-01

Đã sửa 12 mục review giao diện sau v0.7.0. Kiểm tra giỏ và đơn nhân viên ở 320 px, giá theo số lượng, thông báo phí, cổng thẻ giả, menu quản trị, tìm lại khi trống, khoảng cách trang chủ, tạo bản nháp, đặt lại mật khẩu, hướng dẫn quản trị và nhãn hết hàng. Không đổi API hay cách tính tiền.

Kiểm tra staging phát hiện giỏ thành viên thiếu thông báo khi chưa có chính sách giao hàng. Đã bổ sung trường hợp này và kiểm tra khách mua dưới, đúng và trên ngưỡng miễn phí.

## Sau phát hành · UX-02

Áp dụng Concept A trên desktop và mobile cho cửa hàng, tài khoản, thanh toán và quản trị. Giữ các luồng mua và xử lý đơn. Kiểm tra hai lối mua trên banner, ảnh theo danh mục và màu, 320 ảnh WebP trên R2 qua ADM-02, tương thích URL cũ, bố cục 320/390/1440 px và các hành trình E2E hiện có. Xem quy ước ở [07 §9](../07-frontend.md#9-thiết-kế-giao-diện).

## Sau phát hành · UX-03

Đối chiếu 37 mẫu Concept A cho điện thoại và desktop, chỉnh điều hướng, danh sách, chi tiết, giỏ, thanh toán, tài khoản và quản trị. Thêm 16 sản phẩm mẫu bằng công cụ quản trị. Nghiệm thu bằng kiểm tra tìm kiếm với bàn phím, bố cục ở 320/390/1440 px, ảnh R2 và Stripe test từ thẻ bị từ chối tới trả thành công. Giữ các trường và thao tác nghiệp vụ.
