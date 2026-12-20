# Changelog

Mọi thay đổi đáng chú ý của dự án được ghi ở đây.

Định dạng theo [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), phiên bản theo [Semantic Versioning](https://semver.org/spec/v2.0.0.html). Trước `1.0.0`, API có thể đổi giữa các bản minor.

## [Unreleased]

### Changed

- UX-03 · Thanh điều hướng gọn, tìm kiếm mở khi nhận focus, danh mục ba cột trên desktop, trang đăng nhập và tra cứu dùng ảnh đường chạy. Tối ưu bảng quản trị trên màn hình nhỏ. Thêm 16 mẫu thể thao vào dữ liệu staging.
- UX-02 · Concept A cho cửa hàng và quản trị trên điện thoại và máy tính. Trên staging, ảnh sản phẩm dùng Cloudflare R2 qua luồng admin cho 8 nhóm sản phẩm, 10 phối màu, mỗi bộ có 2 góc toàn cảnh và 2 ảnh cận.

### Fixed

- Trang sản phẩm báo "Sắp hết hàng" đúng khi một cỡ đã ẩn vẫn còn nhiều hàng: cỡ ẩn không còn được tính (CAT-09). Luật này chuyển vào domain `ColorwayStock`, như docs/03 mô tả.
- Giữ thông báo miễn phí cho thành viên khi thiếu chính sách giao hàng. Làm rõ điều kiện của khách trên trang chủ và trang sản phẩm (UX-01).
- Giỏ hàng và chi tiết đơn trên màn hình nhỏ, điều hướng quản trị, trạng thái hết hàng, phí giao hàng, thanh toán thẻ, tìm kiếm trống và hướng dẫn nhập liệu (UX-01).

## [0.7.0] - 2026-12-20

### Added

- Kiểm kê bản build GHCR cũ trên staging, bảo vệ image đang chạy, rollback và release (INF-12).
- Hai luồng kiểm thử đầu cuối nối email với tra cứu đơn và tìm kiếm không dấu với danh sách yêu thích (QA-05).
- Cảnh báo sắp hết hàng trên trang chi tiết và gợi ý mẫu cùng dòng, cùng danh mục (CAT-09).

- Lưu và bỏ yêu thích theo từng phối màu ngay trên thẻ sản phẩm hoặc trang chi tiết (WISH-01). Khách xem lại ở `/wishlist`, đăng ký hoặc đăng nhập để gộp vào tài khoản. Hàng ngừng bán vẫn hiện mã để khách có thể bỏ khỏi danh sách.
- Nhấn Enter trong ô tìm kiếm để xem toàn bộ kết quả ở `/search?q=` (WEB-17). Lọc, sắp xếp và đổi trang vẫn giữ từ khóa. Trang danh mục và trang tìm kiếm hiện số sản phẩm cạnh từng lựa chọn, làm mờ lựa chọn có số đếm 0 và gợi ý cách tìm tiếp khi danh sách trống.
- Tìm sản phẩm theo chữ: `GET /api/v1/products?q=` (SRCH-02, ADR-0017). Khớp tên, dòng, màu ("đen"), danh mục, môn ("chạy bộ"); gõ không dấu như có dấu, gõ sai nhẹ vẫn ra ("aero runer" → "Aero Runner"). Chữ tìm được trễ tối đa 1 phút sau khi sửa sản phẩm. Migration V34 bật `unaccent`, `pg_trgm` và thêm schema `search`.
- Số đếm cho từng giá trị bộ lọc: `GET /api/v1/products/facets`, cùng tham số với `/products` (SRCH-02). Mỗi nhóm bỏ qua chính bộ lọc của nó: chọn màu đen vẫn thấy số của màu trắng. Trễ tối đa 1 phút; trang không có từ khóa nhớ thêm 60 giây.
- Ô tìm kiếm ở header gợi ý sản phẩm khi gõ từ 2 ký tự (SRCH-03, `GET /api/v1/search/suggestions?q=`): tối đa 8 sản phẩm, bán chạy trước, gõ không dấu được; dùng được bằng bàn phím và trình đọc màn hình. Trên điện thoại ô nằm ở hàng thứ hai của header.
- Số đo tìm kiếm và facet ở 15.000 sản phẩm, cách chạy lại ở `docs/perf/search.md` (SRCH-01).
- Khách nhận email khi đơn được xác nhận, gửi đi (kèm mã vận đơn), giao xong và bị hủy (NOTI-01). Email hủy nói rõ tiền **sẽ** được hoàn hay không có gì phải hoàn. Thành viên được dẫn tới trang đơn, khách vãng lai tới trang tra cứu đã điền sẵn mã đơn. Staging gửi vào Mailpit.
- Khách vãng lai tra cứu đơn bằng mã đơn và email ở `/orders/lookup` (ORD-13, `POST /api/v1/orders/lookup`): xem trạng thái, hàng, tiền; tên, số điện thoại, địa chỉ bị che. Sai mã hay sai email đều nhận cùng một câu trả lời; staging giới hạn 10 lần/phút mỗi IP. Link ở chân trang.
- Việc sau khi đơn commit (dọn giỏ, xác nhận, số bán) đi qua outbox trong PostgreSQL (EVT-01, ADR-0014): app bị tắt đột ngột thì bật lại vẫn làm nốt, lỗi thì tự thử lại 5 lần, một việc lỗi không kéo theo việc khác. Migration V29. Cách xem và chạy lại sự kiện hỏng ở `docs/runbooks/staging.md` §8.
- RabbitMQ đưa sự kiện từ outbox tới từng bên nhận (EVT-02, ADR-0015): mỗi bên một queue, lỗi thì thử lại giãn dần, hỏng 5 lần thì vào queue lỗi chờ người xem. RabbitMQ tắt thì khách vẫn đặt được đơn, việc sau đơn chờ và tự đi hết khi nó bật lại. Số đo `outbox_lag_seconds`, `events_failed_total`. **Staging cần thêm `RABBITMQ_PASSWORD`**, xem `docs/runbooks/staging.md` §4.
- Đơn thẻ chưa trả có **Đổi cách thanh toán** và **Hủy** (REV-07): hàng về lại giỏ, địa chỉ đã gõ vẫn còn. Dùng được cả với khách vãng lai. API mới `POST /checkout/orders/{n}/cancel`.
- Đơn thẻ hết hạn trả thì trang giỏ báo hàng của đơn nào vừa về, có size bị cắt bớt cũng nói (REV-08). Trang nhập thẻ đếm ngược thời gian giữ hàng.
- Staging giới hạn đặt đơn và đăng nhập, đăng ký, quên mật khẩu theo IP (REV-08): vượt thì 429 `TOO_MANY_REQUESTS`.
- Nhân viên tìm đơn theo mã đơn, email hoặc số điện thoại (`GET /admin/orders?q=`, REV-07).
- Phí giao hàng và mức miễn phí trên web lấy từ server (`GET /checkout/shipping-policy`, REV-07). Trang lỗi riêng cho cửa hàng và trang quản trị.

### Fixed

- Trang sản phẩm và danh mục không tồn tại trả HTTP 404 ngay khi mở đường dẫn, giữ nguyên trang trợ giúp và `noindex` (WEB-18).

- Lời gọi Stripe có hạn tổng 22,5 giây, tính cả lần thử lại; job hết hạn và job hoàn tiền dừng lô trước khi mất khóa (PAY-01, TD-15).
- Khoản hoàn tiền hỏng mãi không còn chặn các khoản sau: mỗi khoản chưa xong được hẹn lại lâu dần, từ 1 phút tới mỗi ngày một lần, và ghi log lỗi khi đã thử 6 lần (PAY-01, TD-23, V33).
- Hoàn tiền Stripe chỉ ghi "đã hoàn" khi Stripe báo xong (REV-08). Trước đây yêu cầu còn chờ đã bị ghi là xong, và lần hoàn hỏng thì thử lại mãi bằng khóa cũ. Tiền tới sau khi đơn đã hủy được ghi nợ trong DB (V31) để job hoàn, không còn trông vào webhook gửi lại.
- Khách vãng lai đặt đơn thẻ rồi đăng nhập: đơn hết hạn thì hàng về giỏ tài khoản, không về giỏ khách cũ (REV-08, V32).
- App chết giữa lúc đặt đơn: gửi lại cùng `Idempotency-Key` sau 2 phút là đặt được, không phải chờ 24 giờ (REV-08).
- Giỏ thiếu hàng thì checkout báo ngay ở bước đầu, không đợi bấm Đặt hàng (REV-08).
- Đặt đơn xong thì giỏ trống ngay, cho cả COD lẫn thẻ (REV-07, ADR-0016). Trước đây đơn thẻ để hàng nằm lại trong giỏ, và mini-cart hiện số cũ một lúc.
- Tab khác đổi size hay thêm bớt trong lúc đang checkout: đơn không còn ra khác thứ khách đang nhìn. Server trả 409 `CART_CHANGED`, tóm tắt tải lại (REV-07). Các tab tự đồng bộ giỏ với nhau.
- Tải lại trang checkout không mất địa chỉ đã gõ; đăng xuất thì bản nháp bị xóa ở mọi tab (REV-07).
- Đổi màu ở trang sản phẩm giữ nguyên size đã chọn; ô số lượng trong giỏ chỉ cho chọn tới số còn bán (REV-07).
- Thêm vào giỏ bấm hai lần thật nhanh không còn mất một món (TD-22).
- App tắt đúng lúc đơn vừa commit: khách gửi lại cùng `Idempotency-Key` nhận đúng đơn đã đặt, không còn bị 409 tới 24 giờ (TD-14).
- Hủy đơn đang chờ trả tiền đúng lúc đặt lại cùng giỏ ở tab khác không còn lỗi 500 (REV-06): hai bên khóa kho và thanh toán ngược thứ tự nên PostgreSQL phải hủy một bên. Job hết hạn chạy trùng lúc khách đặt lại cũng hết lỗi này.
- Sắp xếp "Bán chạy" đếm đơn thật (REV-06): cộng khi đặt COD hoặc trả xong thẻ, trừ khi đơn đó bị hủy. Trước đây chỉ có số liệu mẫu. Đơn đặt trước bản này không được đếm bù.

### Changed

- Bên nhận sự kiện gửi email chạy ngoài transaction DB, gửi xong mới ghi dấu: máy chủ mail chậm không còn giữ kết nối DB (NOTI-01, review A-2). Bên nhận `order-confirmation` (ghi log) được thay bằng `order-email`.
- Thời điểm tạo, sửa của thanh toán do lớp lưu trữ đặt, không còn nằm trong domain (TD-19).
- Staging: trang cửa hàng và admin không còn basic auth, mở như site thật. `/mail` (thấy link đặt lại mật khẩu của mọi người) và readiness vẫn sau basic auth.
- **API (REV-08)**: `GET /cart` có thêm `restored` (có thể `null`); `POST /checkout/quote` có thể trả 409 `INSUFFICIENT_STOCK`.
- **API (REV-07)**: đặt đơn bắt buộc `expectedCartVersion` (lấy từ `cartVersion` của `/checkout/quote`) và phường/xã; sổ địa chỉ cũng bắt buộc phường/xã. Bỏ mã lỗi `CART_ALREADY_ORDERED`, `CHECKOUT_IN_PROGRESS`, `PREVIOUS_ORDER_PAID`, `PREVIOUS_ORDER_PAYMENT_PENDING`; thêm `CART_CHANGED`. Dòng giỏ có thêm `maxQuantity`.
- Bỏ quy tắc "đơn mới thay đơn chờ cũ của cùng giỏ" (BD-09) cùng hai ràng buộc DB, migration V30 (REV-07). Bên nhận sự kiện `cart-cleanup` bị bỏ, queue của nó tự xóa khi app nối RabbitMQ. Queue sự kiện có dead-letter; dấu chống lặp giữ 30 ngày.
- Checkout còn 2 bước: thông tin giao hàng, thanh toán (REV-07).
- Dọn code thừa và cập nhật toàn bộ tài liệu cho khớp code, phần chưa làm đánh dấu ⏳ kèm mốc (REV-06, `docs/reviews/2026-12-17-whole-project.md`). Không đổi API.
- CI chạy đủ ở mọi PR, job có tên riêng (`backend-verify`, `frontend-verify`…) để làm check bắt buộc trên `main` (REPO-01).
- Repo chuyển sang public; `main` có branch protection: bắt buộc PR và sáu check xanh, lịch sử thẳng, cấm force push (REPO-01, đóng TD-04).
- Kế hoạch M6 và lộ trình tới M9 (`docs/sprints/m6-plan.md`, `docs/sprints/roadmap-m6b-m9.md`).

## [0.6.0] - 2026-12-17

Xong M5: cửa hàng chạy trên staging thật, tự deploy; admin và nhân viên làm việc trên web.

### Added

- Đo tải bằng k6 (PERF-04): `load-tests/`; trên staging, danh sách p95 142 ms và chi tiết 95 ms ở 100 RPS, đặt đơn 127 ms ở 20 RPS, không lỗi.
- Tự deploy staging (INF-10): gộp vào `main` thì image đã qua smoke và Trivy được đưa lên staging, smoke test qua internet, hỏng thì tự quay về bản cũ. Rollback bằng nút Run workflow với digest cũ.
- **E2E cho admin và nhân viên** (QA-04): admin tạo sản phẩm, tải ảnh, nhập kho, đưa ra bán thì khách thấy ngay và thêm được vào giỏ (E2E-06); nhân viên đưa đơn COD tới "Đã giao hàng" (E2E-08). Bộ E2E chạy thêm kho ảnh SeaweedFS.
- **Màn hình quản lý sản phẩm cho admin** (WEB-15, chỉ `ADMIN`): `/admin/products` tìm theo tên hoặc mã, lọc trạng thái; tạo và sửa sản phẩm, phối màu, giá, ảnh (tải lên, kéo thả thứ tự), size, tồn kho; đưa ra bán, ngừng bán. Lưu xong thì cửa hàng đổi ngay. Hai admin cùng sửa thì người lưu sau được báo ai vừa sửa, không đè lên nhau. API mới `GET /admin/products/{id}/last-edit`, `GET /admin/products/{id}/stock`. Migration V28.
- Theo dõi hệ thống (INF-11): `/actuator/prometheus` (số request, thời gian trả lời theo route, kết nối DB, JVM; nginx không chuyển ra internet), log JSON có `requestId` ở staging, `/actuator/health/readiness` sau basic auth cho dịch vụ uptime, `backup.sh` báo ra ngoài khi xong (`BACKUP_PING_URL`). Staging được UptimeRobot kiểm tra 5 phút một lần.
- **Màn hình xử lý đơn cho nhân viên** (WEB-16): `/admin/orders` lọc theo trạng thái, ngày đặt; trang chi tiết có nút chuẩn bị hàng, giao vận chuyển (mã vận đơn), xác nhận đã giao, hủy (lý do). Chỉ `STAFF`, `ADMIN`. API mới `GET /admin/orders/{orderNumber}` trả thêm mã vận đơn, ghi chú nội bộ và các bước tiếp theo được phép.
- Nhập hàng, chỉnh kho cho admin (ADM-03): `POST /admin/skus/{id}/stock-adjustments`, ghi sổ ai, bao nhiêu, vì sao. Không bớt được vào hàng đang giữ cho khách (409); gửi lại cùng `Idempotency-Key` không cộng hai lần. Migration V27.
- Ảnh sản phẩm (ADM-02): admin xin địa chỉ rồi tải JPEG, PNG, WebP tối đa 5 MB thẳng lên kho ảnh S3, sau đó gắn, bỏ, xếp lại ảnh của phối màu. Web hiển thị ảnh qua `/media/products/…`. SeaweedFS trong Docker Compose làm kho ở máy dev; staging dùng Cloudflare R2 (biến `IMAGE_S3_*`, `IMAGE_ORIGIN_URL`).
- API quản trị catalog (ADM-01, chỉ `ADMIN`): tạo, sửa, ẩn/hiện danh mục, sản phẩm, phối màu, size; publish và archive; danh sách sản phẩm tìm theo tên, mã phối màu, lọc theo trạng thái. Không xóa cứng. Hai admin cùng sửa một sản phẩm thì người lưu sau nhận 409 `CONCURRENT_MODIFICATION`. Size mới có ngay dòng tồn kho bằng 0. Migration V26.
- Cấu hình staging (INF-10): `infra/staging/` chạy cửa hàng trên một VPS sau nginx với HTTPS tự gia hạn, basic auth cho trang web, hộp thư thử ở `/mail`; script backup DB hằng ngày lên object storage, khôi phục, smoke test. Hướng dẫn ở `docs/runbooks/staging.md`.
- Staging chạy được sau proxy của Cloudflare để không lộ IP máy chủ: nginx lấy IP khách từ `CF-Connecting-IP`, chỉ tin khi kết nối đến từ dải IP của Cloudflare (INF-10).
- Job đêm dọn dữ liệu cũ (CART-06): giỏ vãng lai không đổi gì quá 30 ngày (trừ giỏ đang trả bằng thẻ), phiên đăng nhập đã kết thúc quá 30 ngày cùng refresh token của nó. Giỏ của tài khoản và phiên còn sống không bị đụng tới. Migration V25 thêm index `refresh_token(session_id)`.
- Tài khoản khởi tạo lúc khởi động chọn được vai trò bằng `BOOTSTRAP_STAFF_ROLE` (`STAFF` mặc định, hoặc `ADMIN`), nên có `ADMIN` đầu tiên mà không phải sửa DB (REV-05, review M4 R-1). Email đã có tài khoản thì vẫn giữ vai trò cũ, chỉ ghi cảnh báo.

- Pipeline image (INF-09): `backend.yml`, `frontend.yml` build image ở mọi PR (không đẩy); trên `main` đẩy `ghcr.io/<owner>/strideshop-{backend,frontend}:sha-<commit>` sau khi test xanh, rồi smoke test và quét Trivy (chặn High/Critical đã có bản sửa, ngoại lệ ở `.trivyignore`) trên đúng digest đã đẩy.
- Image Docker cho backend và frontend (INF-08): `backend/Dockerfile` (JRE 21 Alpine, jar tách layer, user không phải root, `HEALTHCHECK` liveness), `frontend/Dockerfile` (Next.js standalone, user `node`). `infra/docker/docker-compose.stack.yml` chạy cả hệ thống từ image sau nginx ở http://localhost:8088, giống cách staging sẽ chạy.

### Changed

- CI tốn ít phút Actions hơn: PR chỉ chạy workflow của phần bị đổi, `mutation` và E2E không chạy lại trên `main`.
- **Làm lại giao diện web** theo lối tối giản đen trắng: hệ màu, chữ, nút, khối dùng chung cho mọi trang; trang chủ, danh sách, chi tiết sản phẩm, giỏ, thanh toán, đăng nhập, tài khoản có bố cục mới; ảnh minh họa seed vẽ lại với nhiều dáng giày. Khu `/admin` có khung riêng với menu bên trái và trang **Tổng quan** (docs/07 §9).
- **Quản trị dễ dùng hơn**: lọc đơn và sản phẩm bằng một cú bấm; trang đơn chỉ ra bước tiếp theo; sản phẩm chưa bán có danh sách việc còn thiếu; mỗi màu thu gọn một dòng; thêm size bằng một cú bấm; chỉnh kho xem trước kết quả.
- **Danh mục mẫu đổi sang tiếng Việt** ("Giày chạy bộ nam" thay cho "Men Shoes Running"), URL không đổi; khách thấy đơn đang ở bước nào.
- Tắt app không còn làm mất việc dở (INF-11): chờ request đang chạy tối đa 20 giây và việc nền (email, dọn giỏ sau khi mua) tối đa 10 giây. `readiness` báo 503 khi mất DB, trước đây vẫn báo 200.
- Publish chặt hơn (ADM-01): mọi phối màu đang hiện phải có ảnh và size, trước đây chỉ cần một (409 `COLORWAY_NOT_READY`).
- **Mã đơn đếm lại từ 1 mỗi năm** (ORD-12, TD-11): `SS-2027-000001` là đơn đầu tiên của 2027 theo giờ Việt Nam; tối đa 999.999 đơn một năm thay vì 999.999 đơn cho mọi năm. Số trong năm liền nhau (đơn đặt hỏng không làm mất số). Migration V24 tiếp tục từ số lớn nhất đã dùng của từng năm.
- **Đổi tên biến**: publishable key Stripe của web là `STRIPE_PUBLISHABLE_KEY` (trước là `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY`), đọc ở server lúc chạy thay vì ghi vào bundle lúc build, nên một image dùng cho mọi môi trường (INF-08, M5 plan D-2). Đổi tên trong `frontend/.env.local`.
- Cookie mặc định có cờ `Secure` (`strideshop.web.cookie-secure` mặc định `true`); chỉ profile `local`, test và E2E tắt vì chạy `http://localhost` (REV-05, review M4 R-2).
- Backend đọc `X-Forwarded-Proto`/`X-Forwarded-For` từ proxy nội bộ (`server.forward-headers-strategy: native`), chuẩn bị chạy sau nginx ở staging (REV-05).
- Hai image nâng gói Alpine lúc build (`apk upgrade`); image frontend bỏ npm, corepack, yarn, không dùng lúc chạy. Lần quét Trivy đầu tiên chặn 12 lỗi High ở base backend và 35 ở npm của base frontend (INF-09).

### Fixed

- Image lúc build ở CI không nhận bản vá mới của Alpine vì `apk upgrade` bị lấy từ cache; nay stage cuối luôn build lại.
- Staff hủy đơn từ màn hình đã cũ có thể hủy nhầm đơn vừa được gửi đi và cộng lại hàng chưa về kho. `POST /admin/orders/{n}/transitions` giờ bắt buộc `from` khi hủy; đơn không còn ở trạng thái đó → 409 (WEB-16, lỗi có từ ORD-10).
- Trang cuối của danh sách đơn cho staff chậm khi có nhiều đơn: với 50.000 đơn từ gần 1 giây còn dưới 0,1 giây (WEB-16, TD-25).
- Image frontend build được từ bản checkout sạch: `frontend/public/` trống nên git không lưu, Dockerfile giờ tự tạo thư mục này. Lỗi có từ INF-08, job `image` ở PR của INF-09 phát hiện.

## [0.5.0] - 2026-12-15

Xong M4: khách có tài khoản; giỏ, đơn và sổ địa chỉ theo tài khoản; tự hủy đơn và được hoàn tiền; nhân viên xử lý đơn qua API; luồng mua chính có E2E chạy trong CI.

### Added

- **Sổ địa chỉ** (CUS-01, FR-ACC-05, ADR-0011): module `customer` mới. Thành viên lưu tối đa 10 địa chỉ, đúng một địa chỉ mặc định, ở trang `/account/addresses` (mục "Sổ địa chỉ" trong menu tài khoản). Ở bước 1 thanh toán chọn được địa chỉ đã lưu, địa chỉ mặc định tự điền sẵn; đơn vẫn chép địa chỉ lúc đặt. API mới `GET/POST/PUT/DELETE /api/v1/me/addresses[/{id}]`; lỗi 409 `ADDRESS_BOOK_FULL`, 404 `ADDRESS_NOT_FOUND`. `V23__customer_address_book.sql`.
- **Giỏ báo trước dòng thiếu hàng** (CART-03, FR-CART-05): mỗi dòng giỏ có thêm `stock` (`IN_STOCK`, `SHORT`: còn nhưng ít hơn số lượng trong giỏ, `OUT`: hết; `null` với sản phẩm ngừng bán), có ở mọi API trả giỏ. Chỉ là mức, không lộ số tồn. Trang giỏ báo ngay dưới dòng đó và khóa nút "Thanh toán" tới khi khách giảm số lượng hoặc xóa dòng, thay vì chỉ biết khi bấm "Đặt hàng". Đặt đơn bị `INSUFFICIENT_STOCK` thì về giỏ và giỏ tự đánh dấu theo tồn kho hiện tại (bỏ cách ghi dòng thiếu vào `sessionStorage` của WEB-10).
- **Quên mật khẩu** (AUTH-03, FR-ACC-04, M4 plan D-12): `POST /api/v1/auth/password/forgot` luôn trả 202 và gửi email chứa link `/reset-password#token=…`, dùng một lần trong 30 phút; xin lại thì link cũ hết tác dụng. `POST /api/v1/auth/password/reset` đặt mật khẩu mới (luật như đăng ký), đăng xuất mọi phiên của tài khoản và không đăng nhập luôn; link hỏng → 400 `RESET_TOKEN_INVALID`. Hai trang web `/forgot-password`, `/reset-password`, link "Quên mật khẩu?" ở trang đăng nhập. Email gửi qua SMTP (`spring-boot-starter-mail`), máy dev dùng **Mailpit** mới thêm vào docker compose (hộp thư ở http://localhost:8025). Cấu hình mới `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`, `MAIL_FROM`, `WEB_BASE_URL` (docs/10 §2). `V21__password_reset.sql`.
- **Nút hủy đơn trên web** (WEB-14, FR-ORD-06): trang chi tiết đơn trong tài khoản có nút "Hủy đơn hàng" khi đơn chưa vào kho xử lý; hỏi lại trước khi hủy, nói trước đơn đã trả sẽ được hoàn tiền. Đơn đã hủy hiện "Đang hoàn tiền" hoặc "Đã hoàn tiền". Đơn vừa được nhân viên xử lý hay vừa bị hủy ở tab khác thì tải lại và nói rõ vì sao không hủy được nữa.
- **Staff xử lý đơn qua API** (ORD-10, FR-ORD-07, FR-ORD-09): `GET /api/v1/admin/orders` (lọc trạng thái, ngày đặt theo giờ Việt Nam, phân trang) và `POST /api/v1/admin/orders/{orderNumber}/transitions` đưa đơn `→ PROCESSING → SHIPPED` (cần mã vận đơn) `→ DELIVERED`, hoặc hủy (cần lý do) cả đơn đang đóng gói và đơn giao thất bại đã về kho: hàng về kho, đơn đã trả thẻ được hoàn tiền như ORD-09. Chỉ `STAFF`, `ADMIN`. Hai staff đổi cùng một đơn → một bên 409. Lịch sử trạng thái ghi thêm tài khoản đã đổi. `V20__order_status_changed_by.sql`.
- **Hủy đơn, hoàn tiền** (ORD-09, FR-ORD-06, [ADR-0013](docs/adr/0013-refund-on-cancel.md)): `POST /api/v1/orders/{orderNumber}/cancel` cho đơn `PENDING_PAYMENT`, `PAID`, `CONFIRMED_COD` của chính mình. Hàng về kho đúng một lần; đơn đã trả thẻ được hoàn đúng một lần, kể cả khi bấm hủy nhiều lần cùng lúc. Cổng thanh toán lỗi lúc hủy thì đơn vẫn hủy và job `refund-retry` hoàn lại mỗi phút. Chi tiết đơn có thêm `refundStatus` (`NONE`, `PENDING`, `REFUNDED`). Đơn đã xử lý hoặc đã hủy → 409 `ORDER_INVALID_TRANSITION`; tiền của đơn thẻ đang chờ chưa rõ → 503 `PAYMENT_NOT_SETTLED`, thử lại sau. Cấu hình mới `strideshop.payment.refund-retry.{interval,batch-size}`. `V19__order_cancellation.sql`.
- **Trang đơn hàng của tôi** (WEB-13, FR-ORD-04): `/account/orders` liệt kê đơn của tài khoản, mới nhất trước, có phân trang; bấm vào xem chi tiết: trạng thái, lịch sử trạng thái, địa chỉ, dòng hàng, tiền. Vào từ menu tài khoản. Chưa đăng nhập thì sang trang đăng nhập rồi quay lại đúng trang. Checkout điền sẵn email của tài khoản.
- **Đơn hàng của thành viên** (ORD-08, FR-ORD-04, FR-CHK-10): đặt đơn khi đã đăng nhập thì đơn thuộc về tài khoản và được miễn phí giao hàng. API mới `GET /api/v1/orders` (mới nhất trước, phân trang) và `GET /api/v1/orders/{orderNumber}`; đơn của người khác trả 404 như không có. Chi tiết đơn có thêm `statusHistory`. Đơn đặt lúc chưa đăng nhập không tự vào tài khoản (BD-15). `V18__customer_orders_index.sql`.
- **Giỏ hàng theo tài khoản** (CART-05, FR-CART-04): đăng nhập hoặc đăng ký xong thì giỏ khách vãng lai vào tài khoản, máy nào đăng nhập cũng thấy; đăng xuất thì máy đó không còn thấy. Size nào vượt 5 sau khi cộng thì cắt còn 5 và báo tên sản phẩm. API mới `POST /api/v1/cart/merge` (cần đăng nhập, gọi lại không cộng thêm). `V17__one_cart_per_customer.sql`.
- **Đăng ký, đăng nhập trên web** (WEB-12, FR-ACC-01, FR-ACC-02): trang `/register`, `/login` và menu tài khoản ở header. Tải lại trang vẫn đăng nhập; access token chỉ nằm trong bộ nhớ. Token hết hạn thì tự làm mới một lần rồi gửi lại, kể cả khi nhiều request hay nhiều tab cùng hết hạn. Đăng xuất ở một tab thì mọi tab ra theo. `?next=` chỉ nhận đường dẫn trong shop. API đăng nhập đặt thêm cookie `signed_in=1` (không chứa dữ liệu) để web biết có phiên.
- **Đăng nhập và phân quyền** (AUTH-02, FR-ACC-02): `POST /api/v1/auth/{login,refresh,logout}`, `GET /api/v1/me`. Access token JWT RS256 15 phút, refresh token trong cookie `HttpOnly` 7 ngày, mỗi lần đổi là đổi cả hai; token đã dùng quay lại thì hủy cả phiên, hai tab đổi cùng lúc thì 409 `REFRESH_RACED`. API công khai không đổi; URL không khai báo thì phải đăng nhập. Cấu hình mới: `JWT_PRIVATE_KEY` (**bắt buộc** ngoài profile `local`), `AUTH_ALLOWED_ORIGINS`, `BOOTSTRAP_STAFF_EMAIL`, `BOOTSTRAP_STAFF_PASSWORD`. `V16__session.sql`.
- **Đăng ký tài khoản** (AUTH-01, FR-ACC-01): `POST /api/v1/auth/register`, module `identity` mới (`V15__identity.sql`). Mật khẩu từ 8 ký tự, từ chối mật khẩu phổ biến (400 `PASSWORD_TOO_COMMON`), lưu bằng BCrypt cost 12; email không phân biệt hoa thường, trùng → 409 `EMAIL_TAKEN`. Chưa có đăng nhập.
- **E2E cho tài khoản và thanh toán thẻ** (QA-03): thành viên lưu địa chỉ, mua lúc chưa đăng nhập, đăng nhập thì giỏ theo vào và địa chỉ mặc định điền sẵn (E2E-03); thẻ bị từ chối thì đơn vẫn chờ, hàng vẫn giữ, trả lại trên cùng lần thanh toán thì xong (E2E-04); thành viên hủy đơn đã trả: đơn hủy, tiền hoàn, hàng về kho (E2E-05). Không cần Stripe: test tự ký webhook bằng secret của lượt chạy.
- **Test E2E bằng Playwright** (QA-02): `e2e/` dựng cả hệ thống (database trống, backend, frontend bản production) rồi đi bằng trình duyệt thật: khách vãng lai tìm, lọc, thêm giỏ, đặt đơn COD (E2E-01); size hoặc sản phẩm hết hàng không mua được (E2E-02). Workflow `e2e` chạy ở mỗi PR, không cần tài khoản Stripe.

### Changed

- Đo lại đặt đơn ở 20 đơn/giây sau M4: p95 54,5 ms, 0 lỗi (mốc M3: 59,1 ms) — [perf/checkout.md §4](docs/perf/checkout.md#4-đo-lại-sau-m4-rel-05). Script đo có thêm bước xem tổng tiền vì `expectedTotal` (REL-05).
- **Đặt đơn phải gửi kèm tổng tiền đã thấy** (ORD-11, BD-12): body `POST /api/v1/checkout/orders` có thêm trường **bắt buộc** `expectedTotal` `{ amount, currency }`, chính là `total` của `/checkout/quote`. Server vẫn tự tính; khác con số đó (giá, khuyến mãi hay phí giao hàng vừa đổi) → 409 `PRICE_CHANGED` kèm tổng cũ và tổng mới, không đặt đơn, không giữ hàng. Trên web: ở lại bước thanh toán, tóm tắt đơn tải lại với tổng mới và câu báo nằm ngay dưới nút "Đặt hàng". Client cũ không gửi trường này nhận 400.
- Đơn của tài khoản chỉ mở được khi đăng nhập đúng tài khoản đó, kể cả trang xác nhận và bước trả thẻ; không cấp cookie `order_access` cho đơn này (ORD-08). Đơn của khách vãng lai không đổi.
- Dọn code thừa và chỗ dùng sai (REV-04): bỏ cách giữ hàng trong bộ nhớ từ M0 (`StockReserver`) không nơi nào dùng; thứ tự khóa SKU chống deadlock nằm một chỗ ở `Reservation`; thêm vào giỏ chỉ hỏi catalog một lần. API không đổi.

### Fixed

- **Hai tab cùng đặt COD một giỏ không còn ra hai đơn** (ORD-11, TD-18): đơn lưu phiên bản giỏ lúc đặt, database cho mỗi trạng thái của một giỏ chỉ một đơn còn hiệu lực; tab tới sau nhận 409 `CART_ALREADY_ORDERED`, web đưa về giỏ. Đơn đã hủy hoặc hết hạn không tính. `V22__order_cart_version.sql`.
- Món thêm vào giỏ ngay sau khi đặt đơn không còn bị xóa cùng giỏ: đơn chắc chắn rồi thì chỉ trừ đúng số lượng đã đặt (CART-05, TD-17).
- E2E chạy ở máy dev lấy nhầm jar backend của phiên bản cũ còn trong `target/` (WEB-12).
- Lỗi trùng khóa của PostgreSQL không còn ghi dữ liệu của dòng bị trùng (ví dụ email) vào log (AUTH-01).
- Ảnh sản phẩm seed hỏng khi web không chạy ở cổng 3000: URL ảnh giờ là đường dẫn `/seed-img/...`, không kèm domain. DB đã seed thì chạy `infra/docker/dev-seed-images.sql`.

## [0.4.0] - 2026-12-14

Xong M3: khách vãng lai mua được hàng từ giỏ tới đơn, trả khi nhận hàng hoặc bằng thẻ (Stripe test mode).

### Added

- **Checkout trên web** (WEB-10, WEB-11; FR-CHK-01): nút "Thanh toán" ở `/cart` → thông tin giao hàng → giao hàng → thanh toán (bước ở `?step=`), báo lỗi tiếng Việt từng ô, tóm tắt đơn do server tính. Thiếu hàng thì về giỏ, dòng thiếu được đánh dấu. Trả bằng thẻ ở `/checkout/payment/{orderNumber}` với Stripe Payment Element: tải lại trang vẫn trả tiếp được trong 1 giờ, thẻ bị từ chối thì thử thẻ khác. Trang xác nhận `/checkout/confirmation/{orderNumber}` hiện đơn, tự hỏi lại tới khi `PAID` (tối đa 30 giây). Không có `NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY` (`frontend/.env.example`) thì thẻ báo "chưa cấu hình", COD vẫn chạy.
- **Tính thử tổng tiền** (ORD-02; FR-CHK-09, FR-CHK-10): `POST /api/v1/checkout/quote`. Giỏ lấy từ cookie, giá lấy từ catalog, client không gửi giá. Miễn phí giao hàng từ 2.000.000 ₫, dưới đó 30.000 ₫ (`strideshop.pricing.shipping.*`). Lỗi 409 `CART_EMPTY`, `CART_ITEM_UNAVAILABLE`.
- **Đặt đơn** (ORD-03; FR-CHK-02, FR-CHK-03, FR-ORD-01..03): `POST /api/v1/checkout/orders` giữ hàng tất cả hoặc không rồi tạo đơn `SS-YYYY-NNNNNN` trong một transaction. COD xác nhận và trừ kho ngay; thẻ chờ trả tiền 15 phút. Thiếu hàng → 409 `INSUFFICIENT_STOCK` liệt kê mọi SKU thiếu. Đặt đơn chỉ ghi DB, không gọi Stripe.
- **`Idempotency-Key`** (ORD-04; FR-CHK-05): header UUID bắt buộc khi đặt đơn. Gửi lại cùng key và cùng body trong 24 giờ nhận lại đúng response cũ (`Idempotent-Replayed: true`). Khác body → 422 `IDEMPOTENCY_KEY_REUSED`; đang xử lý → 409 `REQUEST_IN_PROGRESS`; thiếu key → 400 `IDEMPOTENCY_KEY_REQUIRED`. Frontend gắn key với nội dung đơn và giỏ, chỉ lưu dấu vân tay của body trong trình duyệt.
- **Thanh toán thẻ** (ORD-05, ARCH-01; FR-CHK-06): `POST /api/v1/checkout/orders/{orderNumber}/payment` trả `{ provider, clientSecret }`. Gọi lại thì nhận lại lần thử đang mở, hoặc lần thử mới nếu lần cũ đã hủy. Stripe lỗi → 503 `PAYMENT_PROVIDER_UNAVAILABLE`, đơn vẫn chờ; đơn không trả được nữa → 409 `ORDER_NOT_PAYABLE` hoặc `PAYMENT_CLOSED`. Không có `STRIPE_SECRET_KEY` thì dùng cổng giả `FAKE` (key local: `backend/.env.example`).
- **Webhook Stripe** (ORD-06; FR-CHK-07, FR-CHK-08, BD-11): `POST /api/v1/webhooks/stripe` kiểm chữ ký (sai → 400 `INVALID_WEBHOOK_SIGNATURE`). Tiền về thì thanh toán và đơn thành `PAID`, trừ kho, trong cùng một transaction; sự kiện gửi trùng chỉ có tác dụng một lần. Tiền về khi đơn đã kết thúc thì tự hoàn toàn bộ (ADR-0010).
- **Hết hạn giữ hàng** (ORD-07; FR-CHK-04, BD-10): job mỗi phút đóng đơn thẻ quá 15 phút, nhưng chỉ khi tiền không thể về nữa: hỏi Stripe trước, hủy PaymentIntent rồi mới nhả hàng. Nhiều instance thì một instance chạy (ShedLock). Job mỗi giờ xóa `Idempotency-Key` quá 24 giờ.
- **Đặt lại từ cùng giỏ** (ORD-07; BD-09): mỗi giỏ tối đa một đơn chờ trả tiền, đơn mới thay đơn cũ. Đơn cũ vừa được trả → 409 `PREVIOUS_ORDER_PAID`; chưa chắc → 503 `PREVIOUS_ORDER_PAYMENT_PENDING`; hai tab đặt cùng lúc → 409 `CHECKOUT_IN_PROGRESS`.
- **Xem lại đơn không cần đăng nhập** (ORD-05, M3 plan D-10): `GET /api/v1/checkout/orders/{orderNumber}` với cookie HttpOnly `order_access`, trong 1 giờ; không có quyền thì 404 như không có đơn.
- **Việc sau khi đơn chắc chắn** (TD-10, D-6, BD-13): giỏ được xóa và xác nhận đơn được gửi sau khi đơn đã commit, trên thread riêng; lỗi ở đó không làm hỏng đơn. Xác nhận đơn mới chỉ ghi ra log, email thật ở M6.
- **Module `payment`** tách khỏi `ordering` (ARCH-01; ADR-0011, ADR-0012): mỗi đơn thẻ một thanh toán, nhiều lần thử. Kèm bản đồ bounded context ở `docs/03`.
- Migration `V5`–`V14`: schema `ordering` và `payment`, bảng giữ hàng, `common.idempotency_key`, `common.shedlock`.
- Cấu hình: `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `SCHEDULING_ENABLED`, `DB_POOL_SIZE`, `strideshop.ordering.expiry.{interval,batch-size}`, `strideshop.idempotency.cleanup-cron`.
- Tài liệu: luật nghiệp vụ checkout BD-09..17 (DISC-02), bản đồ bài học theo mốc (`docs/16`), giải thích từng use case kèm code (`docs/17`), các case sai đã gặp (`docs/reviews/`), số đo đặt đơn (`docs/perf/checkout.md`).

### Changed

- Dòng sản phẩm `ORIGINALS` thành `HERITAGE`, bộ lọc `line=originals` thành `line=heritage`; tên màu và mã mẫu trong seed đổi sang tên tự đặt. `V10__neutral_catalog_names.sql` đổi dữ liệu đã có.
- Thuộc tính `Secure` của cookie bật bằng `strideshop.web.cookie-secure` (thay `strideshop.cart.cookie-secure`), dùng chung cho `cart_id` và `order_access`.
- Connection pool khai báo rõ: 10 kết nối, chờ tối đa 5 giây (trước là mặc định 30 giây).
- FR-CART-05 (cảnh báo hết hàng, đổi giá ở giỏ) dời sang M4.

### Fixed

- Hai request cùng sửa một giỏ → 409 `CONCURRENT_MODIFICATION` thay vì 500 (TD-08).
- Thêm vào giỏ một size đang hết hàng → 409 `OUT_OF_STOCK`, giỏ giữ nguyên (CART-04, FR-CAT-05).
- Bấm "Thêm vào giỏ" liên tục không còn làm số trên mini-cart sai (REV-03).
- DB chỉ nhận tiền `VND` (`V9__single_currency.sql`, BD-05).
- ArchUnit kiểm thêm: module không phụ thuộc vòng, `common` không phụ thuộc module nghiệp vụ.

## [0.3.0] - 2026-12-11

Mốc **M2 — Frontend shop**: khách duyệt cửa hàng trên web Next.js và thêm vào giỏ — mega menu, PLP lọc/sắp xếp/phân trang đồng bộ URL (có sheet lọc trên mobile), PDP chọn màu và size, mini-cart và trang giỏ; backend có Cart API cho guest. Số đo Lighthouse đầu tiên ở `docs/perf/web-vitals.md`.

### Added

- **Khởi tạo frontend** (WEB-01): `frontend/` Next.js 16.5 (App Router, Cache Components, TypeScript strict), Tailwind 4, shadcn/ui (Radix), TanStack Query; layout shop (Header có chỗ cho menu và icon giỏ, Footer), design tokens; `lib/api/client.ts` bọc `fetch`, đổi problem+json thành `ApiError`; rewrite `/api/v1/*` tới backend. Types API sinh từ `frontend/openapi.json` (`pnpm gen:api`), file này do `OpenApiExportIT` của backend ghi và kiểm tra. CI `frontend.yml`: lint, format, typecheck, Vitest, build (không cần backend).

- **Ảnh giữ chỗ cho dữ liệu seed** (WEB-08, D-4): route `/seed-img/{shoe|apparel}/{họ màu}/{mã}/{n}.svg` vẽ hình giày/áo chung chung theo màu colorway, cache `immutable`; seed ghi URL này theo `strideshop.seed.image-base-url` (mặc định `http://localhost:3000/seed-img`). DB đã seed trước đó chạy `infra/docker/dev-seed-images.sql`.
- **Mega menu** (WEB-02): header lấy `GET /categories/tree` (cache 300 s, lấy khi có request nên `next build` không cần backend); desktop là NavigationMenu (rê chuột hoặc bàn phím, `aria-expanded`, Esc đóng) Men/Women/Kids › Shoes/Clothing › lá, mobile là sheet; link tới `/{slug}`. API lỗi thì header vẫn hiện, chỉ thiếu menu.
- **PLP** (WEB-03): `/categories/{slug}` render ở server, breadcrumb, tiêu đề kèm tổng số, lưới `ProductCard` (ảnh, rê chuột đổi ảnh 2, giá/giá sale/% giảm, số màu, badge, "Hết hàng"), phân trang `?page=` (đếm từ 1), title/description/canonical; danh sách cache 60 s. `lib/money.ts` là chỗ duy nhất format tiền.
- API PLP: thẻ có thêm `hoverImageUrl` (ảnh thứ 2 của colorway, `null` nếu không có).
- **Lọc và sắp xếp PLP đồng bộ URL** (WEB-04, FR-SRCH-04): `search/lib/filters.ts` đọc/ghi giới tính, dòng, môn, màu, size, khoảng giá, đang giảm giá, sắp xếp, trang ↔ query string (dạng chuẩn, giá trị lạ bị bỏ, đổi bộ lọc về trang 1); sidebar lọc áp dụng ngay, "Bộ lọc đang chọn" + "Xóa tất cả", chọn cách sắp xếp. Chia sẻ link, back/forward ra đúng kết quả.
- **Bộ lọc trên mobile** (WEB-04 co giãn): nút "Lọc (n)" mở sheet; chọn trong sheet chỉ đếm lại số kết quả, "Xem N sản phẩm" mới áp dụng.
- **PDP** (WEB-05): `/products/{slug}/{mã}` render ở server, cache 600 s; slug sai chuyển về URL đúng, mã không có → trang không tìm thấy. Gallery (nút và phím mũi tên), chọn màu đổi URL không tải lại trang, `SizeSelector` (size hết hàng gạch và `aria-disabled`, "Chỉ còn vài size"), giá, badge, mô tả; tồn kho tải lại ở client. "Thêm vào giỏ" bắt buộc chọn size (FR-CART-02). Title, description, canonical, Open Graph.
- **Home** (WEB-06): banner, lối vào Nam/Nữ/Trẻ em, dải "Hàng mới" 8 thẻ (`sort=newest`, cache 300 s).
- **Cart API cho guest** (CART-01): `GET /api/v1/cart`, `POST /cart/items`, `PATCH`/`DELETE /cart/items/{skuId}`, `GET /cart/count`. Cookie `cart_id` HttpOnly, `SameSite=Lax`, 30 ngày, tạo ở lần thêm đầu; cookie sai hoặc giỏ đã mất → giỏ rỗng. Thêm lại cùng SKU thì cộng dồn, tối đa 5 (409 `CART_LINE_LIMIT_EXCEEDED`); `SKU_NOT_FOUND`, `CART_ITEM_NOT_FOUND`. Tên, ảnh, giá luôn lấy hiện tại từ catalog qua `SkuSummaryQueryUseCase`. `V4__cart.sql` (schema `cart`).
- **SEO** (WEB-07): JSON-LD `Product` + `Offer` + `BreadcrumbList` trên PDP, `BreadcrumbList` trên PLP; `/sitemap.xml` (trang chủ, danh mục, mọi colorway, cache 1 ngày) và `/robots.txt`.
- **Add to Bag, mini-cart, trang giỏ** (CART-02): "Thêm vào giỏ" ở PDP tăng số mini-cart ngay (optimistic), API từ chối thì trả số về và báo lỗi bằng toast; header có `MiniCart` đọc `GET /cart/count`; `/cart` liệt kê dòng (ảnh, tên, màu, size, giá), đổi số lượng 1–5, xóa, tạm tính, giỏ trống; dòng sản phẩm đã ngừng bán vẫn hiện để xóa.

### Changed

- **Cấu trúc frontend** (WEB-09, [ADR-0009](docs/adr/0009-frontend-structure.md)): `src/{app,features,shared}`, feature theo module backend (`catalog`, `search`, `cart`, `devseed`) cùng một khuôn thư mục, tên file kebab-case, test trong `__tests__/`, ESLint chặn import sai chiều. URL dựng ở `shared/lib/routes.ts`, câu chữ ở `shared/i18n`, cấu hình lọc ở một file.
- API giỏ trả thêm `maxQuantityPerLine` (giới hạn BD-06) để frontend không chép hằng số.
- `CART_LINE_LIMIT_EXCEEDED` đổi từ 400 sang 409 (xung đột với số đã có trong giỏ, BD-06).
- Backend `0.3.0`; OpenAPI xuất có thứ tự khóa cố định; trường có thể `null` (`sale`, `discountPercent`, `imageUrl`, `description`) đánh dấu `nullable`.

### Fixed

- PLP: thêm `h2` ẩn trước lưới sản phẩm để thứ bậc tiêu đề không nhảy từ `h1` sang `h3` (Lighthouse accessibility 98 → 100).

## [0.2.0] - 2026-12-11

Mốc **M1 — Catalog & PLP (backend)**: domain M0 chạy trong Spring Boot 4 + PostgreSQL; API cây danh mục, trang chi tiết và danh sách sản phẩm (lọc, sắp xếp, phân trang) trên 1.500 sản phẩm seed; giữ hàng chống bán lố ở mức DB.

### Added

- **API danh sách sản phẩm — PLP** (CAT-05, CAT-06, [ADR-0008](docs/adr/0008-search-read-model.md)): `GET /api/v1/products` lọc theo `category` (cả cây con), `gender`, `line`, `color`, `sport`, `size` (chỉ size còn hàng), `priceMin`/`priceMax` theo giá hiệu lực, `onSale`; sắp `price_asc`/`price_desc`/`newest`/`top_sellers` (luôn có `id` làm khóa phụ); phân trang `page`/`pageSize` (mặc định 48, tối đa 96), chỉ trả sản phẩm `PUBLISHED`; tham số sai → 400 `VALIDATION_FAILED`. Truy vấn nằm trong module mới `search` (read model, được đọc bảng `catalog` và `inventory`).
- **Dữ liệu seed + index PLP** (CAT-07): profile `seed` sinh 1.500 sản phẩm (~36.000 SKU, có tồn kho, giá sale, badge, `sold_count`) qua domain, lặp lại được theo `strideshop.seed.random-seed`; `V3__plp_indexes.sql` thêm index giá hiệu lực. Đo `EXPLAIN (ANALYZE, BUFFERS)` + pgbench: p95 ở DB 3,3–7,6 ms ([docs/perf/plp-query.md](docs/perf/plp-query.md)).
- **API trang chi tiết sản phẩm** (CAT-04): `GET /api/v1/products/{colorwayCode}` trả sản phẩm, colorway đang xem (ảnh, giá list/sale/% giảm, badge kể cả NEW, size kèm `IN_STOCK`/`OUT` từ inventory) và các colorway khác; sản phẩm chưa publish → 404 `PRODUCT_NOT_FOUND`.
- **Tồn kho trong DB + giữ hàng chống bán lố** (INV-01): `V2__inventory.sql` (`stock_item` với `CHECK (on_hand - reserved >= 0)`, `inventory_movement`); `ReserveStockUseCase` giữ hàng bằng một câu UPDATE có điều kiện mỗi dòng, khoá SKU tăng dần trong một transaction, thiếu thì báo đủ mọi dòng và rollback; `GetAvailabilityUseCase` cho catalog. Spike: 100 người tranh 10 đôi → đúng 10 thành công, không deadlock ([docs/perf/reserve-spike.md](docs/perf/reserve-spike.md)).
- **API cây danh mục** (CAT-03): `GET /api/v1/categories/tree` trả cây Gender › Category › Sub-category, sắp theo `sort_order`, `Cache-Control: max-age=300, public`. Use case, service, controller đầu tiên của dự án theo khuôn docs/15.
- **Lỗi chuẩn problem+json + OpenAPI** (CAT-08): `GlobalExceptionHandler` đổi mọi lỗi (nghiệp vụ, Spring MVC, lỗi không lường trước) thành `application/problem+json` có `code`, `requestId`, `errors` cho validate; lỗi 500 không lộ chi tiết. `X-Request-Id` trên mọi response và trong log. springdoc-openapi: `/v3/api-docs`, Swagger UI ở profile `local`.
- **Lưu catalog vào PostgreSQL** (CAT-02): JPA entity cho `product`, `colorway` (+ ảnh, badge), `sku`, `category`; `ProductPersistenceAdapter`, `CategoryPersistenceAdapter` tự map entity ↔ domain, lưu lại chỉ ghi dòng thật sự đổi. Thêm `Product.description` và aggregate `Category` (slug/path dẫn xuất từ danh mục cha). Hibernate chỉ `validate` schema, Flyway vẫn là nguồn sự thật.
- **Luật kiến trúc** (INF-06, viết lại ở INF-07): ArchUnit kiểm tra `infrastructure → application → domain` trong từng module, domain không dùng Spring/JPA, module khác chỉ vào qua `application`.
- **PostgreSQL + Flyway cho catalog** (CAT-01): `V1__catalog.sql` tạo schema `catalog` (`category`, `product`, `colorway`, `colorway_image`, `colorway_badge`, `sku`) với CHECK/UNIQUE khớp quy tắc domain; Docker Compose PostgreSQL 16 ở cổng `55432`; profile `local` kết nối vào đó.
- **Integration test trên PostgreSQL thật**: Testcontainers 2 + Failsafe (`*IT`), annotation `@IntegrationTest` dùng chung một context/container; `./mvnw verify` giờ cần Docker.
- **Khung Spring Boot 4.2** (INF-05, [ADR-0006](docs/adr/0006-spring-boot-4.md)): `StrideShopApplication`, cấu hình theo profile (`local`, `test`), bean `Clock` UTC dùng chung, Actuator `health`/`info` (chỉ mở hai endpoint này), virtual threads, lỗi dạng `ProblemDetail`. Version `0.2.0-SNAPSHOT`.
- Kế hoạch M1 — Catalog & PLP (`docs/sprints/m1-plan.md`): 3 sprint, 11 story, quyết định cần chốt (Spring Boot 4, dựng lại aggregate, PLP trong module `search`).

### Changed

- **Vỏ response chung**: API thành công bọc `{ "data": … }` (`UIApiResponse`), danh sách phân trang trả `UIPageResponse` phẳng (`number`, `size`, `totalElements`, `totalPages`, `numberOfElements`, `content`); controller đổi View sang `uidto/response/…Response`. Áp dụng cho cả `GET /categories/tree` và `GET /products/{colorwayCode}` đã có. Lỗi vẫn là `problem+json`.
- **Phân trang** (`UIPageRequestInput`): `page` đếm từ 1, `pageSize` vượt 96 thì kẹp về 96 thay vì báo lỗi. Tham số cỡ trang tên `pageSize`, không phải `size`, vì `size` là size giày/áo.
- Seed tách thành use case, port, adapter JDBC, runner.
- **Đổi cấu trúc và cách viết backend** (INF-07, [ADR-0007](docs/adr/0007-lean-hexagonal-style.md)): package `domain/{model,event,exception,service}`, `common/` thay `shared/`; aggregate là class + Lombok (`@Getter`, `@Builder` trên `rehydrate` để dựng lại từ DB); id là `UUID` (bỏ `ProductId`, `OrderId`, `CartId`, `ReservationId`, `SkuId`); mỗi lỗi nghiệp vụ một exception class (mã lỗi giữ nguyên); domain event `…Event` qua `AggregateRoot.pullDomainEvents()`, chỉ mang kiểu thường để module khác nghe được; `Colorway` có `id`; format google-java-format AOSP. Không đổi nghiệp vụ.
- Docs khớp lại với code `v0.1.1`: điều kiện hủy đơn ở docs/01 (thêm `CONFIRMED_COD`), sơ đồ Catalog ở docs/03 (kiểu của `Sku`, `Colorway`, `Product`), JUnit 6, CHANGELOG viết tay, trạng thái M0 ở docs/13–14, comment workflow CI về branch protection.
- docs/14 viết lại theo khuôn mới, thêm docs/15 (template mẫu cho từng loại file): cấu trúc module, quy ước đặt tên, kiểm tra đầu vào bằng `Preconditions` chỉ ở factory, JPA cho ghi và `JdbcClient` cho truy vấn đọc phức tạp.
- Thêm nợ kỹ thuật TD-07: thanh toán tới muộn sau khi đơn đã `EXPIRED`.

## [0.1.1] - 2026-12-10

### Fixed

Phát hiện khi review lại toàn bộ M0:

- **Đơn COD không có thời điểm trừ kho**: `OrderPlaced` mang thêm `paymentMethod` để inventory commit reservation ngay với đơn COD (trước đây reservation sẽ hết hạn sau 15 phút trong khi đơn COD không thể chuyển sang `EXPIRED`).
- `OrderCancelled` mang `previousStatus` để inventory biết nên release (chưa trừ kho) hay restock (đã trừ kho, kể cả đơn COD).
- Nhận lại hàng trả (`markReturned`) giờ bật `refundRequired` và phát `OrderReturned` (restock + hoàn tiền); trước đây không ai được báo.
- `Reservation` có `orderId` như thiết kế ở docs/03 và bảng `reservation.order_id` ở docs/05; `StockReserver.reserveAll` nhận thêm `orderId`.
- `Money.discountPercentFrom` từ chối giá cao hơn giá gốc (trước đây trả số âm làm tròn sai) và chặn tràn số.

### Changed

- Docs khớp lại với code: FR-ORD-06/07 gồm `CONFIRMED_COD`; sơ đồ `Order`, `Reservation`, `StockItem`, chuỗi tính giá, bảng domain event ở docs/03; cấu trúc module ở docs/14; nợ kỹ thuật TD-06 (dựng lại aggregate từ DB).

## [0.1.0] - 2026-12-10

Mốc **M0 — Nền móng domain**: toàn bộ quy tắc nghiệp vụ cốt lõi bằng Java thuần, có test, chưa có Spring/DB/UI.

### Added

- **Shared kernel**: `Money` (lưu đơn vị nhỏ nhất, chặn cộng khác loại tiền, % giảm giá làm tròn half-up), `Email`, `SkuId`, `DomainException` với mã lỗi ổn định.
- **Catalog**: `Product`, `Colorway`, `Sku`, `Size`, `Slug`, `ArticleCode`, badge (badge "New" tự hết hạn sau 30 ngày), quy tắc publish, cờ `promotionExcluded` (DOM-01, DOM-02).
- **Inventory**:
  - `StockItem` với bất biến `0 ≤ reserved ≤ onHand` cho reserve/release/commit/restock/adjust (DOM-03).
  - `Reservation` giữ hàng 15 phút và `StockReserver` giữ hàng all-or-nothing, báo mọi SKU thiếu, xử lý theo thứ tự SKU giống PostgreSQL (DOM-07).
- **Ordering**:
  - `Order` aggregate với state machine 10 trạng thái, lịch sử `StatusChange`, hoàn tiền khi hủy đơn đã trả, đổi trả trong 30 ngày, domain events qua `pullEvents()` (DOM-04).
  - `OrderLine` snapshot, `OrderCharges`, `ShippingAddress` (chuẩn hóa số điện thoại VN), `OrderNumber` dạng `SS-YYYY-NNNNNN` (DOM-06).
- **Pricing**: `PriceCalculator` chạy chuỗi `PricingRule` (Subtotal → PromoCode → Shipping); `PromoCode` giảm % hoặc số tiền cố định, có thời hạn, giới hạn lượt dùng, đơn tối thiểu, phạm vi danh mục; miễn phí ship cho member hoặc từ ngưỡng (DOM-05).
- **Cart**: `Cart` tối đa 5 mỗi SKU, đổi/xóa dòng, gộp giỏ guest khi đăng nhập và báo SKU bị cắt; không lưu giá (DOM-08).
- **Chất lượng**:
  - ArchUnit kiểm tra domain không phụ thuộc framework, module chỉ gọi nhau qua `api`/`shared`, không có vòng.
  - JaCoCo gate 80% line + branch.
  - Spotless (google-java-format).
  - PIT mutation testing, gate 80%, điểm hiện tại 98% (QA-01).
- **CI/DevOps**:
  - GitHub Actions: job `verify` và `mutation` chạy trên mọi PR.
  - Dependabot cho Maven và GitHub Actions; badge CI.
  - Hook `.githooks/pre-push` chặn push thẳng lên `main` (INF-01..04).
- **Tài liệu**: bộ docs SWE từ khảo sát yêu cầu tới kiến trúc (docs 00–14), 5 ADR, kế hoạch và retro M0, báo cáo mutation testing.

### Changed

- Gộp PR bằng rebase thay cho squash: lịch sử `main` thẳng, giữ từng commit.

### Dependencies

- Maven 3.10.2 (wrapper), JUnit 6.1.3, maven-compiler-plugin 3.16.0, maven-surefire-plugin 3.6.1.
- `actions/checkout` v7, `actions/setup-java` v6, `actions/upload-artifact` v7.

[Unreleased]: https://github.com/hungle123-dev/strideshop/compare/v0.7.0...HEAD
[0.7.0]: https://github.com/hungle123-dev/strideshop/compare/v0.6.0...v0.7.0
[0.6.0]: https://github.com/hungle123-dev/strideshop/compare/v0.5.0...v0.6.0
[0.5.0]: https://github.com/hungle123-dev/strideshop/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/hungle123-dev/strideshop/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/hungle123-dev/strideshop/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/hungle123-dev/strideshop/compare/v0.1.1...v0.2.0
[0.1.1]: https://github.com/hungle123-dev/strideshop/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/hungle123-dev/strideshop/releases/tag/v0.1.0
