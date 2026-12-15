# Kế hoạch M4 — Tài khoản và đơn hàng của tôi

| | |
|---|---|
| **Mục tiêu M4** | Khách đăng ký, đăng nhập được; giỏ theo tài khoản; xem lại và hủy đơn của mình, hủy đơn đã trả thẻ thì tiền tự hoàn; nhân viên chuyển đơn tới `DELIVERED` qua API. Luồng mua hàng chính có test E2E chạy trong CI |
| **Lịch** | 4 sprint × 2 tuần (Sprint 13–16, ~25 giờ/sprint). Roadmap ghi 2 sprint, nhưng ước lượng lại là 61 SP lõi + 5 SP co giãn, **sau khi** đã dời 3 việc sang M6 (Q-1) |
| **Velocity dùng để lập kế hoạch** | 15 SP/sprint. M3 làm 61 SP trong 3 sprint, nhưng 18 SP là việc phát sinh, nên không lấy 20 SP/sprint làm chuẩn |
| **Phiên bản** | backend `0.5.0-SNAPSHOT`, frontend `0.5.0` → tag `v0.5.0` khi xong M4 |
| **Trạng thái** | ✅ Xong — `v0.5.0` (2026-12-15) |

## 1. Tiêu chí hoàn thành M4 (Exit criteria)

- [x] Trên web: đăng ký → đăng nhập → tải lại trang vẫn đăng nhập → đăng xuất. Access token không nằm trong `localStorage` hay cookie mà JavaScript đọc được; refresh token là cookie `HttpOnly` (FR-ACC-01, FR-ACC-02).
- [x] Refresh token dùng lại sau khi đã xoay vòng → cả phiên bị thu hồi. Hai tab làm mới cùng lúc **không** bị đăng xuất.
- [x] Giỏ khách vãng lai theo vào tài khoản khi đăng nhập, mỗi SKU tối đa 5. Sau khi đăng xuất, cookie cũ không mở được giỏ của tài khoản (FR-CART-04).
- [x] Member đặt đơn được miễn phí giao hàng (FR-CHK-10), xem lịch sử và chi tiết đơn (FR-ORD-04). Người khác mở đơn đó → 404.
- [x] Member hủy đơn `PENDING_PAYMENT`, `PAID`, `CONFIRMED_COD` (FR-ORD-06): kho được cộng lại đúng một lần; đơn đã trả thẻ được hoàn đúng một lần, kể cả khi cổng thanh toán lỗi lúc bấm hủy.
- [x] Staff chuyển `PAID`/`CONFIRMED_COD → PROCESSING → SHIPPED → DELIVERED` và hủy đơn đang xử lý hoặc giao thất bại (FR-ORD-07, FR-ORD-09). Member gọi API này → 403. Lịch sử đơn ghi ai đã chuyển.
- [x] Quên mật khẩu: email có link dùng một lần, 30 phút; đổi xong thì mọi phiên cũ bị thu hồi (FR-ACC-04).
- [x] Giỏ báo dòng hết hàng hoặc thiếu hàng trước khi thanh toán (FR-CART-05, CART-03); ~~tổng tiền đổi → 409 `PRICE_CHANGED` (BD-12)~~ xong ở ORD-11.
- [x] E2E-01..05 xanh. CI chạy trên mỗi PR mà không cần tài khoản Stripe; phần dùng thẻ Stripe thật chạy tay (D-11).
- [x] Mỗi luồng ghi mới có test với số lượt **thành công** cùng lúc lớn hơn cỡ connection pool (retro M3).
- [x] Đo lại đặt đơn sau khi có đăng nhập: p95 không tệ hơn mốc ở [perf/checkout.md](../perf/checkout.md) quá 20%.
- [x] Ma trận truy vết [02 §8](../02-srs.md#8-ma-trận-truy-vết-mẫu), CI xanh, JaCoCo ≥ 80%, PIT domain ≥ 80%; tag `v0.5.0`, CHANGELOG, retro M4.

## 2. Cần chốt đầu M4

### 2.1. Phạm vi

Chủ dự án chốt 2026-12-14, theo cả ba đề xuất.

| # | Câu hỏi | Quyết định | Phương án đã bỏ |
|---|---|---|---|
| Q-1 ✅ | Toàn bộ M4 theo SRS là khoảng 75 SP, gần 5 sprint. Bớt gì? | Dời sang **M6**: wishlist (FR-WISH-01), tra cứu đơn guest (FR-ORD-05), "sắp hết hàng" (FR-CAT-06). Wishlist của guest vốn đã ở M6; mã đơn chỉ tới tay guest khi có email thật, cũng ở M6. Sổ địa chỉ là phần co giãn | Giữ cả ba: thêm 1 sprint. Wishlist là *Must* M4 trong SRS nên dời là đổi yêu cầu, không chỉ đổi lịch |
| Q-2 ✅ | Staff có màn hình ở M4 không? | Chỉ **API** (dùng Swagger UI). Màn hình làm cùng admin ở M5, một lần cho cả hai | Làm bảng đơn tối giản ở M4: +5 SP |
| Q-3 ✅ | M5 đưa staging lên internet, còn khóa đăng nhập sai (FR-ACC-03) và rate limit ở M7. Để trống khoảng đó? | Giữ M7, nhưng **staging M5 đặt sau basic auth** cho tới khi M7 xong. Không tốn SP ở M4 | Kéo FR-ACC-03 về M4: +3 SP |

### 2.2. Quyết định kỹ thuật

Đề xuất, đánh dấu ✅ khi chốt ở đầu story tương ứng.

| # | Câu hỏi | Đề xuất | Ghi ở |
|---|---|---|---|
| D-1 ✅ | Module nào? | `identity` (schema `identity`): tài khoản, mật khẩu, vai trò, phiên. Sổ địa chỉ ở module `customer` riêng, chỉ tạo nếu làm CUS-01, theo [ADR-0011](../adr/0011-bounded-contexts.md). Module khác chỉ biết `accountId` | 03, 04, AUTH-01 |
| D-2 ✅ | Theo A1A tới đâu? A1A nhận token do gateway cấp và chỉ kiểm chữ ký (`JwksPort`), không có đăng ký, đăng nhập | Mượn cách chia tầng và phần kiểm token; phần **cấp** token tự thiết kế theo [ADR-0003](../adr/0003-auth-jwt-refresh-cookie.md). Ghi vào [15 §6](../15-backend-code-templates.md#6-những-chỗ-cố-ý-khác-a1a) | 15, AUTH-02 |
| D-3 ✅ | Khóa ký JWT lấy từ đâu? | RS256, khóa riêng qua env `JWT_PRIVATE_KEY`. Profile `local` và test để trống thì tự sinh lúc khởi động: khởi động lại thì access token cũ hỏng, refresh token vẫn dùng được. Profile khác để trống → **không khởi động** | 08, 10, AUTH-02 |
| D-4 ✅ | Hai tab cùng làm mới token: tab chậm gửi token vừa bị thay, trông giống hệt token bị trộm | Hai lớp. Trình duyệt: `navigator.locks` để mỗi lúc một tab làm mới. Server: token vừa bị thay trong **10 giây** → 409 `REFRESH_RACED`, không thu hồi phiên, client thử lại bằng cookie mới. Quá 10 giây → thu hồi cả phiên. Token cũ không bao giờ đổi được token mới | 08, AUTH-02 |
| D-5 ✅ | Trình duyệt biết "có phiên" bằng cách nào mà không phải thử refresh ở mọi lượt xem? | Cookie phụ `signed_in=1`, JavaScript đọc được, không chứa dữ liệu. Chỉ để giao diện quyết định có gọi refresh và có vào `/account` không; quyền thật luôn do API kiểm | 07, WEB-12 |
| D-6 ✅ | Giỏ guest vào tài khoản thế nào? | Frontend gọi `POST /cart/merge` sau khi đăng nhập (identity không gọi ngược `cart`). Tài khoản **chưa có giỏ** → nhận luôn giỏ guest, giữ nguyên id, nên đơn thẻ đang chờ từ giỏ đó vẫn khớp BD-09. **Đã có giỏ** → gộp rồi xóa giỏ guest. Gọi lại lần hai không cộng thêm | 06, CART-05 |
| D-7 ✅ | Cookie `cart_id` sau khi gộp? | Xóa cookie, và giỏ đã có `customer_id` thì **không mở được bằng `cart_id`**. Thiếu bước này thì đăng xuất trên máy chung, người sau vẫn thấy giỏ | 08, CART-05 |
| D-8 ✅ | Hoàn tiền khi hủy đơn `PAID`: gọi Stripe lỗi thì sao? | Hủy đơn, cộng kho và ghi "cần hoàn" (`payment.refund_requested_at`) trong **một** transaction. Gọi Stripe **sau** commit; lỗi thì job mỗi phút thử lại. Idempotency key của Stripe `refund-<pi>` (đã có) chặn hoàn hai lần. Khách thấy "đã hủy, đang hoàn tiền" | ADR-0013, ORD-09 |
| D-9 ✅ | Cộng lại kho đúng một lần bằng cách nào? | Lượt giữ hàng có thêm trạng thái `RETURNED`: `COMMITTED → RETURNED` + `RESTOCK` trong sổ kho, khóa SKU theo thứ tự như mọi thao tác kho khác. Gọi lần hai thì trạng thái chặn | 05, ORD-09 |
| D-10 ✅ | TD-18: hai tab đặt COD cùng giỏ thành hai đơn | Đơn lưu `cart_version`, index UNIQUE `(cart_id, cart_version)` cho đơn chưa `CANCELLED`/`EXPIRED`. Chỉ khóa dòng giỏ như TD-18 ghi là **chưa đủ**: giỏ được xóa sau commit, tab thứ hai chờ xong vẫn thấy giỏ còn hàng. Lỗi → 409 `CART_ALREADY_ORDERED` | 05, ORD-11 |
| D-11 ✅ | E2E cần đơn đã trả thẻ, mà CI không có tài khoản Stripe | CI dùng cổng giả; helper của test tự ký webhook bằng secret test, như `StripeWebhookIT`. Riêng E2E-01 và E2E-04 nhập thẻ thật vào Stripe test mode: chạy tay trước khi phát hành, ghi kết quả vào PR | 09, QA-02 |
| D-12 ✅ | Gửi email quên mật khẩu thế nào khi email bất đồng bộ ở M6? | SMTP qua `spring-boot-starter-mail`, local dùng **Mailpit** trong docker compose. Gửi sau commit bằng `@Async`. Không ghi link đặt lại mật khẩu ra log. Email đơn hàng vẫn để M6 | 10, AUTH-03 |
| D-13 ✅ | Đăng ký email đã tồn tại thì trả gì? | 409 `EMAIL_TAKEN`. Câu này cho biết email có tài khoản, nhưng giấu đi thì cần luồng xác thực email. Đăng nhập sai và quên mật khẩu thì luôn trả lời giống nhau. Xem lại ở M7 | 08, AUTH-01 |
| D-14 ✅ | Tài khoản staff từ đâu ra? | API đăng ký luôn tạo `CUSTOMER`. Tài khoản staff/admin đầu tiên tạo lúc khởi động từ env `BOOTSTRAP_STAFF_EMAIL`, `BOOTSTRAP_STAFF_PASSWORD`; để trống thì không tạo. Không có mật khẩu mặc định trong repo | 08, AUTH-02 |

## 3. Tổng quan

| Sprint | Mục tiêu | Story | SP |
|---|---|---|---|
| 13 | Đăng ký, đăng nhập qua API; E2E đầu tiên chạy trong CI | QA-02, AUTH-01, AUTH-02 (+ REV-04) | 16 + 3 |
| 14 | Đăng nhập trên web, giỏ và đơn theo tài khoản | WEB-12, CART-05, ORD-08, WEB-13 | 16 |
| 15 | Hủy đơn có hoàn tiền, staff xử lý đơn | ORD-09, ORD-10, WEB-14 | 15 |
| 16 | Quên mật khẩu, cảnh báo ở giỏ, phát hành `v0.5.0` | AUTH-03, CART-03, ORD-11, QA-03, REL-05 (+ CUS-01 nếu kịp) | 14 (+5) |

Tổng **61 SP lõi + 5 SP co giãn**.

Thứ tự phụ thuộc:

```
QA-02 (độc lập) ──────────────────────────────────────────────► QA-03 ─► REL-05
AUTH-01 ─► AUTH-02 ─┬─► WEB-12 ─┬─► CART-05 ─► ORD-08 ─► WEB-13 ─┐   ▲
                    │           └─► CUS-01 (co giãn)             ├───┘
                    ├─► ORD-09 ─► ORD-10                         │
                    │       └──────────────────────► WEB-14 ─────┘
                    └─► AUTH-03
CART-03, ORD-11 (độc lập)
```

Khác với roadmap và SRS:

| Thay đổi | Lý do |
|---|---|
| 2 sprint → 4 sprint | Roadmap chưa tính staff xử lý đơn, hoàn tiền khi hủy, và các việc M3 chuyển sang (CART-03, BD-12, TD-17, TD-18) |
| Wishlist, tra cứu đơn guest, "sắp hết hàng" → M6 | Q-1, đã sửa mốc ở [02](../02-srs.md) |
| E2E làm từ Sprint 13, không để cuối | Retro M3: đo tải để tới cuối mốc mới thấy lỗi nặng |

---

## 4. Sprint 13 — "Có tài khoản"

**Sprint goal**: đăng ký, đăng nhập, làm mới phiên, đăng xuất qua API; mỗi PR chạy E2E mua hàng COD.

### QA-02 — Playwright và E2E đầu tiên (3 SP) ✅

- `e2e/` ở gốc repo: Playwright, dựng PostgreSQL + backend + frontend với dữ liệu seed nhỏ, cố định. Job CI riêng, lưu ảnh và trace khi đỏ.
- E2E-01 bản COD (PLP → lọc → PDP → giỏ → checkout → xác nhận), E2E-02 (size hết hàng).
- Acceptance: chạy 10 lần liên tiếp không chập chờn; tổng thời gian job dưới 10 phút.
- *Làm*: dữ liệu là `fixtures.sql` viết tay (3 sản phẩm) thay cho `DevDataSeedService`: seed sinh ngẫu nhiên nên không có sẵn phối màu hết sạch size, và đọc test không biết vì sao kết quả đúng. Backend chạy bằng jar, frontend chạy bản `standalone` như sẽ đóng Docker ở M5. `workers: 1`, `retries: 0`. Chạy 10 lần liên tiếp trên Edge: 30/30 xanh, cả build mất 3 phút. Ba lớp kiểm cuối luồng COD: trang xác nhận, mini-cart về trống, `on_hand` giảm 1.

### AUTH-01 — Module `identity`, đăng ký (5 SP) ✅

- Chốt D-1, D-13. `V15__identity.sql`: `account` (email duy nhất **không phân biệt hoa thường**, băm mật khẩu, vai trò, trạng thái), `refresh_token`.
- `Account` trong domain; `POST /auth/register`. Mật khẩu ≥ 8 ký tự, không nằm trong danh sách phổ biến (file trong repo). BCrypt cost 12.
- **Băm mật khẩu ngoài transaction**: cost 12 mất hàng trăm mili giây CPU; làm trong lúc giữ kết nối DB thì vài người đăng ký cùng lúc là cạn pool, đúng loại lỗi REV-03.
- Acceptance: hai request đăng ký cùng email song song → một thành công, một 409. ArchUnit có `identity` trong `MODULES`. Log không chứa mật khẩu.
- *Làm*: `RegisterAccountService` không có `@Transactional` (có test giữ). `RawPassword` là value object: tối thiểu 8 ký tự, tối đa 72 byte, chuẩn hóa NFKC để mật khẩu tiếng Việt gõ ở hai máy khác nhau vẫn khớp, `toString()` che. Chỉ thêm `spring-security-crypto`; filter chain để AUTH-02. Backend lên `0.5.0-SNAPSHOT`.
- *Khác kế hoạch*: `V15` chỉ có bảng `account`. Bảng `refresh_token` chuyển sang AUTH-02, cùng code dùng nó; cột trạng thái tài khoản để M7, vì ở M4 chưa có gì khóa tài khoản.
- *Test bắt được*: hai đăng ký trùng email cùng lúc làm email lọt vào log qua thông báo lỗi của PostgreSQL → `logServerErrorDetail: false`.
- *Test bắt được (2)*: 50 người đăng ký cùng lúc thỉnh thoảng có một lỗi 500 hết kết nối, dù băm đã ở ngoài transaction. Băm chiếm hết thread thật bên dưới virtual thread, nên request khác cầm kết nối mà không được chạy tiếp. Sửa: băm ở nhóm thread riêng; `PasswordHashingStarvationTest` tái hiện chắc chắn (đỏ với cách cũ). AUTH-02 kiểm mật khẩu cũng phải đi qua nhóm này.
- Giờ tạo, giờ sửa của tài khoản do `AuditEntity` điền, không nằm trong `Account`.
- *Còn lại*: danh sách mật khẩu phổ biến tự soạn (222 mục), M7 thay bằng danh sách lộ lọt thật.

### REV-04 — Dọn code thừa, chỗ dùng sai (3 SP) ✅

Ngoài kế hoạch; chủ dự án yêu cầu soát lại toàn bộ source sau AUTH-01. Tìm bằng phân tích bytecode (method không ai gọi trong code chính) rồi đọc lại từng chỗ.

| Vấn đề | Sửa |
|---|---|
| `StockReserver.reserveAll/commit/release`, `StockItem.reserve/release/commit`: còn sót từ M0, kho thật chạy bằng SQL từ M1. Khoảng 12 test kiểm một luồng không có thật | Xóa |
| Thứ tự khóa SKU (chống deadlock) viết ở ba nơi | Đưa vào `Reservation.getLines()`, đúng cả khi đọc lại từ DB |
| Một mã `CART_LINE_LIMIT_EXCEEDED` mà giỏ trả 409, đơn trả 400 | Đơn không tới được lỗi này (giỏ chặn trước) nên là `IllegalArgumentException` |
| `common` biết URL `/checkout/orders` | `ordering` tự đăng ký filter (`CheckoutIdempotencyConfig`) |
| `UseCase<I, O>`: 4/31 interface dùng, không nơi nào gọi qua nó | Bỏ, sửa quy ước ở docs/14, 15 |
| Thêm vào giỏ hỏi catalog hai lần | Một lần |
| Method chỉ test gọi: `isExpired`, `isTerminal`, `Order.isGuest`, `OrderNumber.year/sequence`, `Colorway.effectivePrice/isOnSale`, `Cart.isEmpty`, `Email.of`, `UIPageResponse.from(page)` | Xóa |
| Frontend: `cn` lấy từ hai chỗ; `index.ts` mở ra thứ không ai dùng | Một chỗ; bỏ, `search/index.ts` xóa hẳn |

Giữ lại, vì có mốc dùng cụ thể: gộp giỏ, giao hàng, `restock` (M4); sửa sản phẩm, `adjust`, trả hàng (M5); mã giảm giá (M6). `Payment` mang giờ không cần thiết: TD-19.

Bài học: domain viết sớm ở M0, trước khi biết DB sẽ làm gì, là nguồn của phần lớn code thừa. Từ giờ chỉ viết method khi có use case gọi.

### AUTH-02 — Đăng nhập, phiên, phân quyền (8 SP) ✅

- Chốt D-2, D-3, D-4, D-14. `POST /auth/login`, `/auth/refresh`, `/auth/logout`; access token 15 phút, refresh token 7 ngày, xoay vòng, DB chỉ giữ SHA-256.
- Spring Security resource server theo [08 §2](../08-security.md#2-phân-quyền-authorization). API công khai hiện có phải chạy y như cũ khi không có token.
- Lỗi 401/403 vẫn là `problem+json`. Endpoint dùng cookie (`/auth/refresh`, `/auth/logout`) kiểm header `Origin`.
- Email không tồn tại vẫn chạy BCrypt một lần, để thời gian trả lời không lộ email nào có tài khoản.
- Acceptance: IT cho từng nhánh: sai mật khẩu, hết hạn, dùng lại sau 10 giây → thu hồi cả phiên, đua trong 10 giây → 409 mà phiên còn. Token giả, token ký bằng khóa khác, `alg: none` → 401. **Bảng kiểm mọi endpoint × mọi vai trò.**
- **Phần cốt lõi**: luồng xoay vòng refresh token, chủ dự án tự viết hoặc giải thích lại được từng dòng.
- *Chốt thêm với chủ dự án*: mỗi lần đổi token thì tính lại 7 ngày, nên khách vào shop đều không phải đăng nhập lại.
- *Làm*: luật xoay vòng nằm trọn ở `Session.use` (Java thuần); `SessionLifecycle` lo khóa dòng và transaction, **trả kết quả thay vì ném lỗi** để việc hủy phiên được commit. Giải thích từng bước ở [docs/17 §17](../17-usecase-walkthrough.md#17-đăng-nhập-và-giữ-phiên).
- *Khác kế hoạch*: khóa JWT tự sinh theo cấu hình `generate-missing-key` (bật ở `local` và test) thay vì theo tên profile, vì bộ E2E chạy không có profile. Cookie phụ `signed_in` (D-5) để WEB-12.
- *Phát hiện khi làm*: `IdempotencyFilter` phải chạy sau lớp bảo mật, nếu không 401 vì token hết hạn bị lưu theo key và khách không đặt lại được đơn bằng key đó.
- *Kiểm test*: cố ý ném lỗi trong cùng transaction, bỏ khóa dòng, đảo thứ tự filter: mỗi lần đều có đúng một test đỏ.
- *Còn lại*: dọn phiên cũ (TD-20); access token vẫn dùng được tối đa 15 phút sau khi đăng xuất (ADR-0003).

**Demo cuối sprint**: Swagger UI đăng ký → đăng nhập → gọi `/me`; CI hiện job E2E xanh.

---

## 5. Sprint 14 — "Giỏ và đơn của tôi"

**Sprint goal**: đăng nhập trên web, giỏ đi theo tài khoản, xem lại được đơn đã đặt.

### WEB-12 — Đăng ký, đăng nhập trên web (5 SP) ✅

- Chốt D-5. Feature `features/identity` (ADR-0009): form đăng ký, đăng nhập, menu tài khoản ở header.
- Access token chỉ trong bộ nhớ; API trả 401 thì làm mới **một lần** rồi gửi lại. Nhiều request cùng nhận 401 thì dùng chung một lần làm mới.
- Đăng nhập, đăng xuất → xóa cache của TanStack Query, để người sau không thấy dữ liệu người trước.
- `?next=` chỉ nhận đường dẫn nội bộ, chặn chuyển hướng ra trang lạ.
- Acceptance: test hai tab, test 5 request cùng nhận 401 → một lần làm mới.
- *Làm*: token và luật làm mới ở `shared/lib/session.ts`, `apiFetch` tự dùng nên `cart`, `ordering` không phải sửa. Đăng nhập, đăng xuất xếp hàng chung khóa với làm mới token, nếu không kết quả đổi token của phiên cũ về sau sẽ ghi đè cookie của phiên mới. Giải thích ở [docs/17 §17](../17-usecase-walkthrough.md#17-đăng-nhập-và-giữ-phiên), bước 6.
- *Khác kế hoạch*: đăng xuất thì **tải lại cả trang**, không chỉ xóa cache TanStack Query. Next.js giữ vài trang vừa xem (ẩn) cùng form đang gõ, nên xóa cache thôi thì người sau mở `/checkout` vẫn thấy địa chỉ của người trước. Các tab khác cũng tải lại theo (`BroadcastChannel`).
- *Thêm khi review*: ô nhập lại mật khẩu ở đăng ký và nút hiện mật khẩu ở cả hai form. Chưa có quên mật khẩu (AUTH-03) nên gõ nhầm lúc đăng ký là mất tài khoản. Ẩn nút hiện mật khẩu có sẵn của Edge (`::-ms-reveal`) để không có hai con mắt. Lỗi từ server (email đã có tài khoản, mật khẩu quá phổ biến) hiện ngay dưới ô sai, gõ lại thì mất; ô bỏ trống nói rõ thiếu gì, cả ở checkout.
- *Không gửi lại* request khi phiên đã hết hoặc token mới là của tài khoản khác: thao tác của người này không được chạy dưới tên người kia.
- *Kiểm test*: phá lần lượt 8 cơ chế (chung một lần đổi, khóa giữa các tab, thử lại khi 409, xóa cache…): lần nào cũng có test đỏ. E2E thêm `account.spec.ts`; cả bộ chạy 6 lần liên tiếp, 36/36 xanh.
- *Phát hiện khi làm*: script E2E lấy jar đầu tiên trong `backend/target`, ở máy dev là bản `0.4.0` cũ. Giờ lấy đúng phiên bản trong `pom.xml`.
- *Còn lại*: chặn khách chưa đăng nhập vào `/account` làm ở WEB-13, cùng trang đầu tiên của `/account`.

### CART-05 — Giỏ của member, gộp giỏ (5 SP) ✅

- Chốt D-6, D-7. `Cart.mergeFrom` đã có từ DOM-08; thêm `POST /cart/merge`, đọc giỏ theo tài khoản, index UNIQUE `customer_id`.
- SKU bị cắt còn 5 thì báo cho khách biết dòng nào.
- TD-17: sau khi đặt, chỉ trừ số lượng **đã nằm trong đơn**, không xóa cả giỏ.
- Acceptance: gộp hai lần song song không cộng đôi; đăng xuất rồi gửi lại `cart_id` cũ → giỏ rỗng; thêm món mới ngay sau khi đặt thì món đó còn.
- *Làm*: `CartFinder` là chỗ duy nhất quyết định ai mở được giỏ nào. Cộng và xóa giỏ vãng lai nằm trong một transaction (`CartMerger`), thua request khác thì `MergeCartService` thử lại từ đầu. Web gộp giỏ trước khi báo cho trang là đã đăng nhập. Giải thích ở [docs/17 §18](../17-usecase-walkthrough.md#18-đăng-nhập-thì-giỏ-đi-theo).
- *Phát hiện khi làm*: gộp giỏ và thêm hàng cùng lúc bị deadlock, vì Hibernate xóa `cart_line` trước `cart`, ngược với lúc thêm. Giờ khóa dòng `cart` trước khi xóa.
- *Kiểm test*: phá lần lượt 7 cơ chế ở backend (xóa giỏ vãng lai, transaction, thử lại, khóa dòng giỏ, chặn cookie cũ…) và 4 ở web: lần nào cũng có test đỏ. Vừa gộp vừa thêm hàng được lặp 20 lần ở mỗi lượt chạy. E2E thêm vào `account.spec.ts`.
- *Còn lại*: đơn thẻ đang chờ của giỏ vãng lai khi tài khoản đã có giỏ (TD-21). E2E còn làm lộ một lỗi có từ M2: khách mới bấm thêm hai lần thật nhanh thì mất một món (TD-22).

### ORD-08 — Đơn của member (3 SP) ✅

- Đặt đơn khi đã đăng nhập: đơn gắn `customer_id`, miễn phí giao hàng (FR-CHK-10). Guest vẫn đặt được như cũ.
- `GET /orders` (mới nhất trước, phân trang), `GET /orders/{orderNumber}`. Kiểm chủ đơn ở tầng application: đơn của người khác → 404, không phải 403.
- Đơn guest cũ không tự gắn vào tài khoản (BD-15).
- Acceptance: test đọc đơn người khác; `EXPLAIN` cho index `(customer_id, placed_at DESC)` ghi ở `docs/perf/`.
- *Làm*: `OrderAccess` là chỗ duy nhất quyết định ai mở được đơn nào, dùng chung cho `/orders/{n}`, trang xác nhận và trả thẻ. Index một phần `ix_orders_customer_placed_at`: 27 ms → 0,4 ms ở 500 nghìn đơn ([perf/customer-orders.md](../perf/customer-orders.md)).
- *Khác kế hoạch*: đơn của tài khoản không được cấp cookie `order_access`. Cookie sống 1 giờ kể cả sau khi đăng xuất, nên trên máy chung người sau mở được đơn có địa chỉ của người trước (cùng lý do với D-7). Chi tiết đơn có thêm `statusHistory` để WEB-13 hiện lịch sử trạng thái.
- *Kiểm test*: phá lần lượt 7 chỗ (kiểm chủ đơn, ghi chủ đơn, lọc danh sách, miễn phí giao hàng, không cấp cookie…): lần nào cũng có test đỏ.

### WEB-13 — Trang tài khoản và lịch sử đơn (3 SP) ✅

- `/account/orders` và chi tiết đơn: trạng thái, dòng hàng, tiền, địa chỉ, lịch sử trạng thái. Checkout điền sẵn email.
- Dùng lại phần hiển thị đơn của trang xác nhận (WEB-11).
- *Làm*: hai lớp chặn `/account/*`. `src/proxy.ts` (Next 16 đổi tên middleware thành proxy) đưa người không có cookie `signed_in` sang `/login?next=` trước khi tải trang. `AccountGate` lo trường hợp cookie còn mà phiên đã hết, hoặc hết phiên lúc đang xem. Quyền xem đơn vẫn do API kiểm. Cookie `signed_in` là `SameSite=Strict` nên bấm link từ trang khác (email) thì proxy không thấy; khách ghé trang đăng nhập rồi tự quay lại, E2E có bước này. Phần hiển thị đơn tách ra `order-details.tsx`, trang xác nhận dùng chung. Menu tài khoản có "Đơn hàng của tôi". Email ở checkout điền sẵn khi biết là ai; khách tự gõ email khác thì giữ nguyên.
- *Khác kế hoạch*: bước đầu của lịch sử ghi "Đã đặt hàng" thay vì "Chờ thanh toán": đơn COD cũng bắt đầu ở `PENDING_PAYMENT`. Giờ hiện theo giờ Việt Nam (`shared/lib/date.ts`), máy khách đặt múi giờ nào cũng thấy như nhau. `Pagination` chuyển từ `search` sang `shared` để hai feature dùng chung.
- *Kiểm test*: phá lần lượt 10 chỗ (proxy, `AccountGate` hai chỗ, điền email hai chỗ, nhãn lịch sử, 404, `?page=`, gọi đúng trang, múi giờ): lần nào cũng có test đỏ. E2E `account.spec.ts` thêm test WEB-13; cả bộ chạy 2 lượt, 18/18 xanh.

**Demo cuối sprint**: thêm giỏ khi chưa đăng nhập → đăng nhập → giỏ còn nguyên → đặt đơn → xem lại trong lịch sử.

---

## 6. Sprint 15 — "Hủy đơn, xử lý đơn"

**Sprint goal**: hủy đơn thì tiền và hàng đều về đúng chỗ; staff đưa đơn tới `DELIVERED`.

### ORD-09 — Member hủy đơn (8 SP) ✅

Story khó nhất mốc: đụng cả đơn, kho và tiền.

- Chốt D-8, D-9, viết **ADR-0013** "Hoàn tiền khi hủy đơn".

| Đơn đang ở | Hủy thì |
|---|---|
| `PENDING_PAYMENT` | Hỏi cổng trước, như đơn hết hạn (dùng lại `SettlePaymentUseCase`, `PendingOrderCloser`). Cổng báo đã thu → đơn thành `PAID` rồi hủy theo dòng dưới |
| `PAID` | Một transaction: đơn `CANCELLED`, kho cộng lại, ghi cần hoàn. Sau commit: gọi cổng hoàn tiền |
| `CONFIRMED_COD` | Một transaction: đơn `CANCELLED`, kho cộng lại. Không có tiền để hoàn |
| Trạng thái khác | 409 |

- `POST /orders/{orderNumber}/cancel`. `payment` có `RequestRefundUseCase` và job thử lại (ShedLock).
- Acceptance:
  - Bấm hủy hai lần cùng lúc → kho cộng một lần, hoàn một lần.
  - Cổng lỗi lúc hủy → đơn vẫn `CANCELLED`, job hoàn được ở lượt sau.
  - Member hủy đúng lúc staff bấm "đóng gói" → một bên thắng, bên kia 409, kho khớp.
  - 50 đơn bị hủy cùng lúc → không treo pool.
- **Phần cốt lõi**: thứ tự các bước quanh transaction, chủ dự án tự viết hoặc giải thích lại được từng dòng.
- *Chốt thêm với chủ dự án*: đơn thẻ đang chờ mà chưa rõ tiền có về không (cổng đang xử lý, cổng lỗi, khách vừa mở bước trả) → 503 `PAYMENT_NOT_SETTLED`, đơn không đổi. Hủy đơn đã hủy → 409 như bảng trên. Chi tiết đơn có `refundStatus` ngay trong ORD-09 để WEB-14 chỉ còn làm giao diện. Job hoàn tiền có index một phần kèm số đo.
- *Làm*: `OrderCanceller` là transaction duy nhất hủy đơn đã bán: đọc lại đơn → hủy → **lưu đơn trước tiên** (khóa dòng, bên thua dừng trước khi đụng kho hay tiền) → nhập lại kho → ghi nợ hoàn. `CancelOrderService` không mở transaction: hỏi cổng trước (đơn chờ), hoàn tiền sau commit, lỗi thì để job `refund-retry`. Đơn chờ thì dùng lại `PendingOrderCloser`. `V19`: lượt giữ thêm `RETURNED`, `payment.refund_requested_at`, index `ix_payment_refund_pending` (19,4 ms → 0,57 ms, [perf/refund-retry.md](../perf/refund-retry.md)). Cổng giả đếm số lần hoàn và giả lập lỗi được.
- *Test bắt được*: ShedLock nhớ trong bộ nhớ là dòng khóa đã có; test xóa dòng đó thì lần chạy sau không giành được khóa, job trả `null`. Chỉ một test chạy job thật, các test khác gọi thẳng use case.
- *Phá tay*: đảo cộng kho lên trước lưu đơn → `OrderCancellerTest` đỏ 2 test; bỏ ghi nợ hoàn → đỏ 1 test.
- *Còn lại*: job hoàn tiền chưa có lùi thời gian và chưa nhận ra Stripe báo "đã hoàn" sau 24 giờ (TD-23). TD-19 dời sang M5 cùng TD-23.

### ORD-10 — Staff xử lý đơn qua API (5 SP) ✅

- `GET /admin/orders` (lọc trạng thái, ngày), `POST /admin/orders/{orderNumber}/transitions`. `AdminOrderController` nằm trong `ordering`.
- Domain thêm `PROCESSING → CANCELLED`, `SHIPPED → CANCELLED` (FR-ORD-09). Đơn `SHIPPED` chỉ cộng kho khi staff xác nhận hàng đã về (BD-17). Chuyển sang `SHIPPED` phải có mã vận đơn.
- `order_status_history` thêm cột người thực hiện.
- Acceptance: member và guest gọi → 403/401; hai staff chuyển cùng đơn cùng lúc → một bên 409.
- *Chốt*: hủy đơn `SHIPPED` là **một** bước, lần bấm hủy chính là staff xác nhận hàng đã về kho, kho cộng ngay. Staff không hủy đơn còn chờ tiền (409): tiền có thể đang về, đơn đó để khách hủy hoặc job hết hạn đóng sau khi hỏi cổng. Danh sách lọc ngày theo giờ cửa hàng (`Asia/Ho_Chi_Minh`), tính cả hai đầu. Người thực hiện là cột `changed_by uuid` (NULL với hệ thống và guest), không FK sang `identity`. Chưa thêm index cho danh sách: chưa có số đo cho thấy cần.
- *Làm*: `TransitionOrderService` không mở transaction, như `CancelOrderService`: bước giao hàng đi qua `OrderAdvancer` (một transaction, chỉ ghi đơn); hủy đi qua `OrderCanceller.cancelForStaff`, cùng thứ tự với lúc khách hủy (lưu đơn trước, nhập kho, ghi nợ hoàn), hoàn tiền sau commit. Đơn đã thu tiền qua cổng (`paymentRef`) thì hủy phải hoàn, đơn COD thì không, kể cả khi đã gửi đi.
- *Test bắt được*: thêm `PROCESSING → CANCELLED` vào bảng chuyển trạng thái thì khách cũng hủy được đơn đang đóng gói: test đua member với staff của ORD-09 đỏ. Luật "khách chỉ hủy trước khi vào kho" chuyển vào domain (`Order.cancelByCustomer`), `OrderCanceller` tách hai lối cho khách và cho staff.
- *Phá tay*: bỏ đoạn chặn staff hủy đơn còn chờ tiền → `TransitionOrderServiceTest` đỏ. PIT: 427 đột biến, giết 96%.

### WEB-14 — Nút hủy đơn (2 SP) ✅

- Hỏi lại trước khi hủy; hiện "đang hoàn tiền" và "đã hoàn tiền". Đơn vừa đổi trạng thái → tải lại, nói rõ vì sao không hủy được nữa.
- *Làm*: nút ở trang chi tiết đơn (`/account/orders/[n]`), chỉ hiện khi đơn `PENDING_PAYMENT`, `PAID`, `CONFIRMED_COD`. Hỏi lại bằng `AlertDialog` mới ở `shared/ui` (radix, như `Sheet`), câu hỏi nói trước đơn đã trả sẽ được hoàn tiền. 409 thì tải lại đơn và nói theo trạng thái mới: tab khác đã hủy thì báo đã hủy chứ không báo lỗi. Dòng "Hoàn tiền" nằm trong khung thông tin đơn, nên trang xác nhận của guest cũng có.
- *Phá tay*: bỏ tải lại đơn khi 409 → 2 test đỏ; bỏ khóa nút lúc đang hủy → 1 test đỏ.

**Demo cuối sprint**: trả thẻ test → hủy → thấy tiền hoàn ở Stripe Dashboard, kho cộng lại; một đơn khác đi hết tới `DELIVERED`.

---

## 7. Sprint 16 — "Hoàn thiện"

**Sprint goal**: hết nợ từ M3, E2E-01..05 xanh, phát hành `v0.5.0`.

### AUTH-03 — Quên mật khẩu (4 SP) ✅

- Chốt D-12. `POST /auth/password/forgot` luôn 202; `/auth/password/reset`; hai trang web tương ứng; Mailpit trong compose.
- Token ngẫu nhiên, DB giữ bản băm, 30 phút, dùng một lần. Đổi xong thu hồi mọi phiên.
- Acceptance: hai lần dùng cùng link song song → một thành công; địa chỉ trong link lấy từ cấu hình, **không** lấy từ header `Host`.
- *Chốt với chủ dự án* (2026-12-15): D-12 như đề xuất. **Mỗi tài khoản một link**: bảng `identity.password_reset` khóa chính `account_id`, xin lại thì `INSERT … ON CONFLICT` ghi đè, link cũ chết; bảng không phình, không cần index hay job dọn. Đổi xong **về trang đăng nhập**, không đăng nhập luôn: ai cầm link email cũng không có phiên ngay.
- *Làm*: `ResetPasswordService` không mở transaction: xem trước link (đọc không khóa, chỉ để khỏi băm vô ích), chặn mật khẩu phổ biến, băm, rồi `PasswordResetLifecycle.complete` trong một transaction khóa link → tài khoản → phiên: đánh dấu link đã dùng, đổi `password_hash`, `UPDATE` hủy mọi phiên. `ForgotPasswordService` cũng không mở transaction: ghi link (tự commit) rồi mới gọi `SmtpPasswordResetMailAdapter` (`@Async`). Token đặt sau `#` trong link nên không vào log truy cập hay `Referer`; trang web xóa nó khỏi thanh địa chỉ khi đọc. Reset xong xóa luôn cookie phiên của trình duyệt đó. Mã lỗi mới 400 `RESET_TOKEN_INVALID`, một mã cho mọi lý do. IT dùng `SentMails` thay máy chủ SMTP (mã hóa MIME thật, chỉ bỏ bước gửi). Tắt health check mail: máy chủ mail ngừng thì shop vẫn bán được.
- *Không thêm index* `session.account_id` cho câu hủy mọi phiên: `EXPLAIN (ANALYZE, BUFFERS)` trên 200.000 phiên quét cả bảng ~17 ms, chỉ chạy khi đặt lại mật khẩu (docs/05).
- *Còn lại*: chưa giới hạn số email gửi tới một địa chỉ, ai cũng làm đầy hộp thư người khác được: rate limit ở M7 (Q-3). Chấp nhận: lần đăng nhập đã kiểm đúng mật khẩu cũ ngay trước khi đổi vẫn mở được phiên sau đó (khe vài trăm ms), access token cũ sống tới 15 phút. E2E cho luồng này không thuộc QA-03.
- *Phá tay*: bỏ `resets.save(reset)` trong `PasswordResetLifecycle` → `PasswordResetServicesTest` đỏ, và 3 IT đỏ (dùng lại link, 8 tab cùng một link, log). PIT: 433 đột biến, giết 97%; `PasswordReset`, `Account` 100%. Thêm phần 21 vào [docs/17](../17-usecase-walkthrough.md#21-quên-mật-khẩu).

### CART-03 — Cảnh báo ở giỏ (3 SP) ✅

- FR-CART-05: `GET /cart` kèm mức tồn kho từng dòng; dòng thiếu hàng được đánh dấu, nút "Thanh toán" khóa tới khi sửa. API chỉ trả mức, không trả số tồn chính xác ([08 §4](../08-security.md#4-threat-model-stride--luồng-checkout)).
- *Chốt* (2026-12-15, Claude chọn theo hướng dễ dùng): mỗi dòng có `stock` = `IN_STOCK` / `SHORT` / `OUT` so với **số lượng đang ở giỏ**, `null` cho dòng ngừng bán. Không trả "còn mấy đôi", kể cả khi `SHORT`: khách giảm dần (tối đa 4 lần vì mỗi SKU ≤ 5), mỗi lần sửa đều nhận cờ mới ngay. Cờ có ở **mọi** response trả giỏ, không chỉ `GET`. Web bỏ cách ghi dòng thiếu vào `sessionStorage` của WEB-10 (`short-lines`): giữ hai nguồn thì có lúc trái nhau (kho đã đủ lại mà nút vẫn khóa), nên server là nguồn duy nhất; mất câu "Chỉ còn N sản phẩm" lấy từ lỗi `INSUFFICIENT_STOCK`.
- *Làm*: `inventory` thêm `StockCoverage` và `StockItem.coverage(quantity)` (so ở domain, như `level`), port `CheckStockUseCase` / `CheckStockService` đọc tồn cả giỏ bằng một câu. `CartViewAssembler` hỏi một lần cho các dòng còn bán rồi gắn vào `CartLineView.stock`. Không đổi schema. Web: `cart-line-item` báo dưới dòng (`role="alert"`), `cart-summary` khóa nút và có câu tóm tắt.
- *Còn lại*: cờ là ảnh chụp lúc đọc; giỏ không giữ hàng (BD-01) nên vẫn có thể thiếu lúc đặt, khi đó vẫn là 409 `INSUFFICIENT_STOCK` và về giỏ như trước. Mini-cart không hiện cờ.
- *Phá tay*: đổi `a < quantity` thành `a <= quantity` trong `StockItem.coverage` → 2 ca `StockItemTest` và `CheckStockServiceTest` đỏ; cho `CartViewAssembler` luôn gửi `null` → 2 test `CartServicesTest` và `CartIT` đỏ.

### ORD-11 — Tổng tiền đã thấy, đơn trùng (3 SP) ✅

- BD-12: `expectedTotal` bắt buộc khi đặt; khác tổng server → 409 `PRICE_CHANGED` kèm báo giá mới. Không đặt đơn, không giữ hàng.
- TD-18 theo D-10: `V…__order_cart_version.sql`.
- Acceptance: 8 tab cùng đặt COD một giỏ → đúng một đơn.
- *Chốt* (2026-12-15, chủ dự án để Claude chọn theo hướng dễ dùng): D-10 như đề xuất. `PRICE_CHANGED` trả **tổng cũ và tổng mới** chứ không cả báo giá: exception ở domain chỉ cần `Money`, web vốn đã tự tải lại `/checkout/quote` để vẽ tóm tắt. Web nhận `PRICE_CHANGED` thì **ở lại bước 3**, giữ form, tải lại báo giá, câu báo nằm ngay dưới nút "Đặt hàng"; nhận `CART_ALREADY_ORDERED` thì về giỏ như các lỗi giỏ khác.
- *Làm*: `V22__order_cart_version.sql`: cột `orders.cart_version`, `uk_orders_cart_version (cart_id, cart_version) WHERE status NOT IN ('CANCELLED', 'EXPIRED')`. Giỏ trả phiên bản cùng các dòng trong **một** câu SELECT (`CartQueryUseCase.contents`, `@EntityGraph` → `LEFT JOIN cart_line`), để phiên bản đúng là của chính các dòng đó. `OrderPlacer` so tổng ngay sau khi tính, trước khi nhả đơn cũ hay giữ hàng; `Order.place` nhận `cartVersion` (đi cùng `cartId`). Vi phạm index → 409 `CART_ALREADY_ORDERED`; hai đơn thẻ cùng phiên bản vẫn ra `CHECKOUT_IN_PROGRESS` vì PostgreSQL kiểm `uk_orders_pending_cart` trước. Web gửi `total` của báo giá đang hiện, khóa nút lúc báo giá đang tải lại. IT gửi tổng lấy từ `/checkout/quote` như web (`support/QuotedTotal`).
- *Đo*: index không phục vụ câu đọc nào; mỗi đơn mới tốn thêm 3 buffer, 17 MB cho 500.000 đơn ([perf/order-cart-version.md](../perf/order-cart-version.md)).
- *Còn lại*: khách sửa giỏ ở tab này đúng lúc tab kia đang đặt thì là hai trạng thái giỏ khác nhau, ra hai đơn, phần hàng chung bị đặt hai lần; cần sửa giỏ trong khoảng một lần đặt đơn (vài chục ms), staff gọi xác nhận đơn COD. Khi giá đổi mà giỏ có đơn thẻ chờ, lần thử thanh toán của đơn đó đã bị hủy ở cổng trước khi so tổng (như mọi lỗi khác của bước đặt); đơn cũ vẫn chờ tới hết hạn, khách đặt lại với tổng mới thì đơn mới thay nó.
- *Phá tay*: bỏ dòng `throw new PriceChangedException` trong `OrderPlacer` → 2 test `OrderPlacerTest` và 1 test `PlaceOrderIT` đỏ; bỏ `uk_orders_cart_version` khỏi V22 → `OrderPersistenceAdapterIT` đỏ và test 8 tab của `CheckoutConcurrencyIT` đỏ cả 3 lần lặp. Thêm phần 22 vào [docs/17](../17-usecase-walkthrough.md#22-giá-đổi-và-hai-tab-cùng-đặt).

### QA-03 — E2E cho tài khoản và hủy đơn (3 SP) ✅

- E2E-03 (gộp giỏ; phần địa chỉ đã lưu chỉ khi CUS-01 xong), E2E-04, E2E-05. Cách tạo đơn đã trả theo D-11.
- *Làm*: `member-journeys.spec.ts` (E2E-03: lưu địa chỉ ở sổ → mua lúc chưa đăng nhập → đăng nhập, giỏ theo vào, địa chỉ mặc định điền sẵn, số điện thoại đã chuẩn hóa; E2E-05: đơn thẻ đã trả → hủy trên web → `CANCELLED`, "Đã hoàn tiền", tồn kho về đúng như trước), `card-payment.spec.ts` (E2E-04: webhook `payment_failed` → đơn vẫn `PENDING_PAYMENT`, hàng vẫn giữ; mở lại ra đúng PaymentIntent cũ, webhook `succeeded` → trang đang mở tự chuyển sang đã trả). `support/payments.ts` thay Stripe theo D-11; backend E2E có `STRIPE_WEBHOOK_SECRET`, bản build web có publishable key giả để chọn được "Thẻ" (cổng giả nên không dựng form Stripe). Helper giao diện dùng chung chuyển sang `support/shop.ts`. Cả bộ chạy 3 lần liền (`--repeat-each=3`): 36/36 xanh.
- *Còn lại*: bản nhập thẻ thật của E2E-01, E2E-04 chạy tay với Stripe test mode lúc phát hành (D-11).

### REL-05 — Phát hành `v0.5.0` (1 SP) ✅

- Như REL-04: ma trận, CHANGELOG, đo lại đặt đơn, retro, tag + GitHub Release. Cập nhật [docs/17](../17-usecase-walkthrough.md) cho các use case mới.
- *Làm*: đo lại đặt đơn 20 đơn/giây, cùng dữ liệu và cách chạy với mốc M3: p95 54,5 ms (mốc 59,1 ms), cùng một SKU 48,8 ms, 0 lỗi ([perf/checkout.md §4](../perf/checkout.md#4-đo-lại-sau-m4-rel-05)); script đo thêm bước `/checkout/quote` vì `expectedTotal`. Chạy tay với Stripe test mode (D-11) qua backend local + `stripe listen`, thẻ xác nhận bằng API Stripe (`pm_card_visa`, `pm_card_chargeDeclined`) thay vì gõ vào ô nhập thẻ (giao diện nhập thẻ không đổi từ M3): E2E-01 bản thẻ → `PAID`; E2E-04 lần đầu bị từ chối (`generic_decline`, webhook `payment_failed` tới), đơn vẫn `PENDING_PAYMENT`, mở lại ra cùng PaymentIntent, trả lại → `PAID`; E2E-05 thành viên hủy đơn đã trả → `CANCELLED`, Stripe tạo đúng một refund 1.930.000 VND `succeeded`. docs/17 đã có phần 17–24 cho các use case M4. Ma trận 02 §8.4, CHANGELOG `[0.5.0]`, README, 13, phiên bản backend `0.5.0`, frontend `0.5.0`.

### CUS-01 — Sổ địa chỉ (5 SP, co giãn) ✅

- FR-ACC-05: module `customer`, tối đa 10 địa chỉ, một mặc định (index UNIQUE một phần); chọn địa chỉ ở checkout. Trễ thì dời đầu M5.
- *Chốt* (2026-12-15; module `customer` theo ADR-0011 do chủ dự án chốt, còn lại Claude chọn theo hướng dễ dùng): API đúng dòng đã định ở docs/06 (`/me/addresses[/{id}]`, GET/POST/PUT/DELETE), đặt mặc định bằng `makeDefault` trong body chứ không thêm endpoint. Mọi API trả cả sổ, mặc định đứng đầu. **Mặc định là cột `default_address_id` trên sổ**, không phải index UNIQUE một phần như dòng trên: hai mặc định không ghi được, và không vướng việc đổi mặc định cần hai câu UPDATE mà index UNIQUE không hoãn được (docs/05). Địa chỉ đầu tiên tự thành mặc định; xoá mặc định thì địa chỉ cũ nhất còn lại thay. Checkout điền sẵn địa chỉ mặc định khi các ô còn trống, đơn vẫn chép địa chỉ. Luật số điện thoại chuyển vào `common.PhoneNumber` (như `Email`) và frontend `shared/lib/address-fields`, để địa chỉ đã lưu luôn đặt đơn được.
- *Làm*: `V23__customer_address_book.sql`; aggregate `AddressBook` (≤ 10, đúng một mặc định) với `Address`, `AddressDetails`; mỗi lần ghi `lockOrOpen` (`INSERT … ON CONFLICT DO NOTHING` rồi `SELECT … FOR UPDATE`) nên các lần ghi vào một sổ chạy lần lượt. Web: feature `customer` (trang quản lý, `SavedAddressPicker` ở bước 1 checkout), mục "Sổ địa chỉ" trong menu tài khoản. `AddressBookIT`: 20 lần thêm cùng lúc vào một sổ → đúng 10 cái 201, 10 cái 409; nhiều sổ hơn cỡ pool cùng lúc → tất cả 201; DB chặn mặc định trỏ sang sổ khác và số điện thoại chưa chuẩn hoá. `AccessControlIT` thêm 4 endpoint (chỉ người đã đăng nhập). Đi từng bước ở [17 §24](../17-usecase-walkthrough.md#24-sổ-địa-chỉ).
- *Còn lại*: checkout chưa có ô "lưu địa chỉ này vào sổ"; khách lưu ở trang sổ địa chỉ.

**Demo cuối sprint**: chạy E2E-01..05 trước người xem.

---

## 8. Rủi ro và điều chỉnh phạm vi

| Rủi ro | Xử lý |
|---|---|
| Thêm Spring Security làm hỏng API công khai đang chạy | Bảng kiểm endpoint × vai trò ở AUTH-02; QA-02 làm trước nên E2E mua hàng bắt được |
| Hoàn tiền hai lần, hoặc hủy mà không hoàn | D-8: ghi "cần hoàn" cùng transaction với hủy; trạng thái + idempotency key của Stripe; test đua |
| Lại một lỗi treo pool như REV-03 | Băm mật khẩu, gửi email, gọi cổng đều ngoài transaction; mỗi luồng ghi có test vượt cỡ pool |
| Lộ dữ liệu giữa hai người dùng chung máy | D-7, xóa cache khi đăng xuất, test đọc đơn người khác |
| Chưa có khóa đăng nhập sai tới M7 | Q-3 |
| E2E chập chờn | Dữ liệu seed cố định, chờ theo trạng thái chứ không chờ theo giây; test đỏ chập chờn thì sửa ngay, không chạy lại cho xanh |
| ORD-09 tràn sprint | Đường cắt theo thứ tự: CUS-01 → WEB-14 gộp vào WEB-13 → CART-03 sang M5. Không cắt test đua của ORD-09 |
| AI viết hộ phần cốt lõi ([13 §6](../13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát)) | Hai phần đánh dấu "cốt lõi" (AUTH-02, ORD-09): không merge khi chủ dự án chưa giải thích lại được |

Không làm ở M4: đăng nhập Google, xác thực email, khóa tài khoản, rate limit (M7); màn hình admin, trả hàng (M5); email đơn hàng, outbox, mã giảm giá (M6).

## 9. Retro M4

> **Bản nháp**: Claude viết từ số liệu. Phần cảm nhận cần chủ dự án tự viết lại.

### 9.1. Số liệu

| | Kế hoạch | Thực tế |
|---|---|---|
| Story | 61 SP lõi + 5 SP co giãn, 4 sprint | 69 SP: xong hết phần lõi, cả CUS-01 (co giãn), thêm REV-04 (3) |
| Test backend | giữ ngưỡng | 975 unit + 358 IT (M3: 734 + 200), JaCoCo ≥ 80%, PIT domain đạt ngưỡng ở mọi PR |
| Test frontend | — | 242 test Vitest (M3: 122) |
| E2E | E2E-01..05 trong CI | 12 test Playwright ở mỗi PR (E2E-01..05 và các luồng tài khoản), chạy lặp 3 lần không chập chờn; phần thẻ Stripe thật chạy tay lúc phát hành |
| Đặt đơn ở 20 RPS | p95 không tệ hơn 20% | p95 54,5 ms (mốc 59,1 ms) ([perf/checkout.md §4](../perf/checkout.md#4-đo-lại-sau-m4-rel-05)) |

### 9.2. Làm tốt

- Làm theo retro M3: E2E có từ Sprint 13, và luồng ghi nào cũng có test với số lượt thành công cùng lúc lớn hơn cỡ pool (đăng ký, đăng nhập, gộp giỏ, hủy đơn, staff, quên mật khẩu, sổ địa chỉ). Không có lỗi treo pool nào như REV-03.
- Bảng quyền kiểm theo endpoint thật (`AccessControlIT`) bắt được endpoint mới quên khai báo ngay ở CUS-01.
- Ràng buộc quan trọng nằm trong DB: đơn trùng theo `(cart_id, cart_version)`, địa chỉ mặc định là một cột + khóa ngoại hai cột, cộng kho một lần nhờ trạng thái `RETURNED`.
- Hoàn tiền tách khỏi transaction hủy đơn (D-8) và chạy được với Stripe thật lúc phát hành.

### 9.3. Cần cải thiện

- Roadmap ghi M4 là 2 sprint, thực tế 4. Ước lượng ban đầu bỏ sót staff xử lý đơn, hoàn tiền và việc M3 chuyển sang.
- CI không bao giờ dựng form Stripe: E2E thẻ dùng cổng giả và webhook tự ký, nên ô nhập thẻ chỉ được kiểm khi chạy tay.
- Máy dev thiếu bộ nhớ làm Docker treo giữa CUS-01, mất thời gian chờ thay vì làm.
- *(Chủ dự án bổ sung: phần cốt lõi nào đã tự viết hoặc tự giải thích lại được sau khi đọc [docs/17](../17-usecase-walkthrough.md) phần 17–24.)*

### 9.4. Mang sang M5

- Màn hình đơn cho staff cùng trang admin (Q-2); staging đặt sau basic auth tới khi có khóa đăng nhập sai ở M7 (Q-3).
- Đo bằng k6 trên môi trường giống thật, có cả đơn của thành viên.
- Nợ kỹ thuật mới của M4: TD-19..TD-23 ([13](../13-roadmap-backlog.md)). Checkout chưa có ô "lưu địa chỉ này vào sổ" (CUS-01).
