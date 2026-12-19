# 08 — Bảo mật

| | |
|---|---|
| **Đọc trước** | [G8.01 OWASP](file:///D:/LearningSE/Lessons/gd8-bao-mat/01-owasp.md), [G8.02 Authentication](file:///D:/LearningSE/Lessons/gd8-bao-mat/02-authentication.md), [G8.03 Authorization](file:///D:/LearningSE/Lessons/gd8-bao-mat/03-authorization.md), [G8.04 Mã hóa & secret](file:///D:/LearningSE/Lessons/gd8-bao-mat/04-ma-hoa-secret.md), [G8.05 Bảo mật API](file:///D:/LearningSE/Lessons/gd8-bao-mat/05-bao-mat-api-supply-chain.md), [G8.06 Threat modeling](file:///D:/LearningSE/Lessons/gd8-bao-mat/06-threat-modeling.md) |
| **ADR** | [0003 JWT + refresh cookie](adr/0003-auth-jwt-refresh-cookie.md) |

## 1. Xác thực (Authentication)

```mermaid
sequenceDiagram
  participant B as Browser
  participant A as API
  participant DB as DB
  B->>A: POST /auth/login {email, password}
  A->>DB: tìm tài khoản, kiểm mật khẩu
  A->>DB: mở session, lưu SHA-256 của R1
  A-->>B: access token (JWT 15') + cookie refresh_token=R1
  Note over B: access token giữ trong bộ nhớ JS
  B->>A: GET /me (Authorization: Bearer …)
  Note over A: chỉ kiểm chữ ký và hạn, không hỏi DB
  B->>A: GET /me → 401, access token hết hạn
  B->>A: POST /auth/refresh (cookie R1)
  A->>DB: khóa dòng R1, đánh dấu đã dùng, lưu R2, gia hạn session 7 ngày
  A-->>B: access token mới + cookie R2
  alt R1 quay lại trong 10 giây
    A-->>B: 409 REFRESH_RACED (hai tab), session còn nguyên
  else R1 quay lại sau 10 giây
    A->>DB: hủy cả session
    A-->>B: 401 SESSION_ENDED, phải đăng nhập lại
  end
```

| Mục | Quyết định |
|---|---|
| Hash mật khẩu | BCrypt cost 12 (`DelegatingPasswordEncoder` để đổi thuật toán sau). Băm **ngoài transaction**: mất hàng trăm ms, giữ kết nối DB trong lúc đó là cạn pool. Băm ở **nhóm thread thật riêng** (nửa số nhân CPU), không trên virtual thread của request: virtual thread không bị ép nhường, nhiều người đăng ký cùng lúc sẽ chiếm hết CPU của mọi request khác (AUTH-01) |
| Access token | JWT ký **RS256**, 15 phút, claims: `iss`, `sub` (id tài khoản), `roles`, `iat`, `exp`, `jti`; không có email vì ai cũng đọc được nội dung JWT. Chỉ nhận RS256 với đúng khóa của mình, nên `alg: none` hay khóa khác bị từ chối. Khóa ở env `JWT_PRIVATE_KEY`, thiếu thì app không khởi động (trừ local, test: tự sinh) |
| Refresh token | Chuỗi ngẫu nhiên 256-bit, DB chỉ lưu SHA-256, mỗi token dùng **một lần**, mỗi lần đổi tính lại 7 ngày. Token đã dùng quay lại: trong 10 giây là hai tab đua nhau (409, thử lại), sau đó là bị trộm (hủy cả phiên). Luật nằm ở `Session.use`. **Cái giá chấp nhận**: server đã đổi token mà trình duyệt mất mạng trước khi nhận cookie mới thì nó còn giữ token cũ, nhìn giống hệt kẻ trộm, và khách phải đăng nhập lại. Server không phân biệt được hai trường hợp nên chọn bên an toàn |
| Phía trình duyệt (WEB-12) | Access token chỉ ở trong biến của `shared/lib/session.ts`. Cookie `signed_in=1` đọc được bằng JavaScript nhưng chỉ là gợi ý "có phiên", ai cũng tự đặt được nên API không tin nó. Làm mới token xếp hàng giữa các tab bằng `navigator.locks`. Đăng xuất thì tải lại trang ở mọi tab. `?next=` chỉ nhận đường dẫn trong shop (chống open redirect) |
| Logout | Hủy phiên và xóa cookie; access token tự hết hạn sau ≤ 15 phút |
| Khóa tài khoản (M7) | 5 lần sai / 15 phút (FR-ACC-03) + rate limit theo IP. Trước đó staging (M5) đặt sau basic auth (M4 plan Q-3); từ 2026-12-19 trang web mở, nginx giới hạn đăng nhập 10 lần mỗi phút theo IP (REV-08), `/mail` vẫn sau basic auth |
| Quên mật khẩu (AUTH-03) | Token ngẫu nhiên 256-bit, DB chỉ lưu SHA-256, dùng **một lần**, 30 phút; mỗi tài khoản một link, xin lại thì link cũ chết. Đổi mật khẩu, đánh dấu link đã dùng và hủy **mọi phiên** trong một transaction, khóa dòng link trước nên hai request cùng link chỉ một cái thành công. Băm mật khẩu mới ngoài transaction. `/password/forgot` luôn 202 và gửi mail `@Async` sau commit, nên không dò được email nào có tài khoản qua nội dung hay thời gian trả lời. Link lấy địa chỉ từ cấu hình (`WEB_BASE_URL`), không từ header `Host` (chống đầu độc link). Token nằm sau `#` (không vào log, `Referer`), trang web xóa nó khỏi thanh địa chỉ ngay khi đọc. Không đăng nhập luôn sau khi đổi: người cầm link email vẫn phải gõ mật khẩu mới. Không ghi token, link, email ra log. **Chưa có**: giới hạn số email gửi tới một địa chỉ (spam hộp thư người khác) — rate limit ở M7. **Chấp nhận**: một lần đăng nhập đã kiểm mật khẩu cũ đúng ngay trước khi đổi vẫn có thể mở phiên sau khi đổi (khe vài trăm ms); access token cũ sống tới 15 phút |
| OAuth2 (M7) | Spring Security OAuth2 Client với Google, liên kết theo email đã xác thực |

## 2. Phân quyền (Authorization)

**RBAC** cho chức năng + **kiểm tra sở hữu** (ownership — một dạng ABAC) cho dữ liệu.

| Quyền | ANONYMOUS | CUSTOMER | STAFF | ADMIN |
|---|---|---|---|---|
| Xem catalog | ✅ | ✅ | ✅ | ✅ |
| Giỏ, checkout | ✅ | ✅ | ✅ | ✅ |
| Xem/hủy đơn của **mình** | Xem đơn vừa đặt trong 1 giờ (cookie `order_access`); tra bằng mã + email (ORD-13: chỉ xem, che tên, số điện thoại, địa chỉ; sai gì cũng cùng một 404; 10 lần/phút mỗi IP) | ✅ | — | — |
| Sổ địa chỉ của **mình** | — | ✅ | ✅ | ✅ |
| Xem/xử lý mọi đơn | — | — | ✅ | ✅ |
| CRUD catalog, tồn kho, khuyến mãi | — | — | — | ✅ |

Bảng URL × vai trò nằm ở **một chỗ**: [`SecurityConfig`](../backend/src/main/java/com/strideshop/identity/infrastructure/security/SecurityConfig.java) (AUTH-02).

- Mặc định là cấm: API mới quên khai báo thì phải đăng nhập mới gọi được. `AccessControlIT` liệt kê mọi endpoint app thật sự có, so với bảng trong test rồi gọi thử bằng từng vai trò; thêm endpoint mà quên bảng thì test đỏ.
- API công khai không cần token, nhưng **có gửi token thì token phải đúng**: hết hạn → 401 để client đổi token, thay vì lặng lẽ coi người đang đăng nhập là khách vãng lai. Riêng `/auth/**` bỏ qua header `Authorization`.
- Response không tự đặt `Cache-Control` thì Spring Security đặt `no-store`: dữ liệu riêng tư không bị lưu lại vì quên. Muốn được cache thì API phải tự khai báo, như cây danh mục.
- 401 `UNAUTHENTICATED` = chưa biết bạn là ai; 403 `FORBIDDEN` = biết rồi nhưng không được phép. Đều là problem+json.
- Lớp này đứng **trước** `IdempotencyFilter`: ngược lại thì 401 bị lưu theo key, đổi token xong gửi lại vẫn nhận 401 cũ.

Kiểm tra sở hữu đặt ở **tầng application**, không chỉ ở controller: mọi use case mở đơn đều đi qua `OrderAccess` (`openForCustomer`, `openForStaff`…), không được phép thì 404 như không có đơn (chống IDOR).

## 3. OWASP Top 10 — checklist áp dụng

⏳ là phần chưa có, làm ở mốc ghi kèm ([lộ trình](sprints/roadmap-m6b-m9.md)).

| Rủi ro | Biện pháp trong StrideShop |
|---|---|
| A01 Broken Access Control | Ownership check, test IDOR tự động (user A đọc đơn user B → 404), admin route tách prefix |
| A02 Cryptographic Failures | HTTPS bắt buộc + HSTS; BCrypt; không tự viết crypto; secret không nằm trong repo |
| A03 Injection | JPA/parameter binding; không nối chuỗi SQL; sort field dùng whitelist enum |
| A04 Insecure Design | Threat model (mục 4), tính giá ở server, reserve tồn kho, giới hạn số lượng |
| A05 Security Misconfiguration | Tắt Swagger/Actuator nhạy cảm ở prod; error không lộ stack trace; security headers (mục dưới) |
| A06 Vulnerable Components | Dependabot; Trivy quét image trong CI, fail nếu High/Critical đã có bản sửa |
| A07 Auth Failures | Refresh rotation, thông báo lỗi đăng nhập chung chung, chặn mật khẩu phổ biến. ⏳ M7: lockout, rate limit |
| A08 Software & Data Integrity | Xác thực chữ ký webhook Stripe; deploy đúng digest image đã quét; `trivy-action` pin bằng SHA. ⏳ M7: pin SHA mọi action ngoài GitHub, SBOM |
| A09 Logging & Monitoring Failures | Log sự kiện bảo mật (login fail, đổi mật khẩu); sổ kho và lịch sử đơn ghi ai làm. ⏳ M7: audit log cho thao tác admin. ⏳ M8: alert |
| A10 SSRF | Không fetch URL do người dùng nhập; upload ảnh qua presigned URL thay vì server tải hộ (ADM-02): tên file do server sinh, loại và số byte nằm trong chữ ký, backend đọc những byte đầu để chắc là ảnh thật, không nhận SVG |

**CSRF**: API dùng Bearer token trong header → không bị CSRF. Riêng các endpoint dựa vào **cookie** (`/auth/refresh`, giỏ hàng guest `cart_id`) cần: `SameSite`, kiểm tra header `Origin`, hoặc double-submit token. Đã làm (AUTH-02): cookie `refresh_token` là `SameSite=Strict`, và `/auth/refresh`, `/auth/logout` kiểm `Origin` theo `AUTH_ALLOWED_ORIGINS` (403 `ORIGIN_NOT_ALLOWED`). Giỏ dùng `SameSite=Lax`.

**Giỏ của tài khoản** (CART-05): chỉ mở được bằng access token. Giỏ đã có `customer_id` thì cookie `cart_id` không mở được nữa, và gộp xong server xóa cookie này; nhờ vậy đăng xuất trên máy chung thì người sau không thấy giỏ. Luật nằm một chỗ ở `CartFinder`.

**Đơn của tài khoản** (ORD-08): mã đơn tăng dần nên đoán được, mà trong đơn có tên, số điện thoại, địa chỉ. `OrderAccess` là chỗ duy nhất quyết định ai mở được đơn: đơn của tài khoản chỉ chủ đơn mở được, đơn guest cần cookie `order_access`. Không được phép thì 404 giống hệt mã không có thật.

**Security headers**: nginx ở staging đặt `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`. ⏳ M7: `Content-Security-Policy` (phải cho `js.stripe.com`), `Permissions-Policy`.

## 4. Threat model (STRIDE) — luồng Checkout

```
[Browser] ──HTTPS──► [Next.js] ──► [API] ──► [PostgreSQL]
     │                               │  ▲
     └──────► [Stripe.js] ──► [Stripe] ──webhook──┘
  Ranh giới tin cậy: Internet | Hạ tầng của ta | Bên thứ ba
```

| STRIDE | Mối đe dọa | Giảm thiểu |
|---|---|---|
| **S**poofing | Giả webhook Stripe để đánh dấu đơn đã trả | Xác thực `Stripe-Signature` (HMAC), rồi tra lần thử theo id PaymentIntent mà chính server đã tạo; số tiền do server đặt lúc tạo nên không đọc từ webhook |
| **T**ampering | Sửa giá trong request | Server tự tính giá, request không chứa giá |
| **R**epudiation | Admin chỉnh tồn kho rồi chối | `inventory_movement` có actor và lý do bắt buộc; ⏳ M7: audit log cho phần còn lại |
| **I**nformation disclosure | Dò đơn người khác | Mã đơn không đủ để mở: cần là chủ đơn hoặc có cookie `order_access`, sai thì 404 giống nhau. Tra đơn (ORD-13): cần cả mã lẫn email, sai gì cũng cùng một 404, kết quả che bớt, nginx giới hạn 10 lần/phút mỗi IP. Email đơn hàng không chứa số điện thoại, địa chỉ hay thông tin thẻ (NOTI-01) |
| **I**nformation disclosure | Lộ số tồn kho chính xác | API công khai chỉ trả `IN_STOCK/LOW/OUT` |
| **D**enial of service | Bot spam reserve để "khóa" hết hàng | Giới hạn 5/SKU, reservation 15', một đơn chờ mỗi giỏ. ⏳ M7 rate limit, ⏳ M8 CAPTCHA ở bước Drop |
| **E**levation of privilege | Customer gọi `/admin/**` | RBAC ở filter chain + test phân quyền |

## 5. Quản lý secret

| Môi trường | Cách |
|---|---|
| Local | File `.env` (trong `.gitignore`), `.env.example` có key giả |
| CI | GitHub Actions Secrets / Environments |
| Cloud | Secret manager của nhà cung cấp hoặc biến môi trường nền tảng |

JWT mang `kid` (dấu vân tay của khóa), nhưng app chỉ nhận một khóa: đổi `JWT_PRIVATE_KEY` thì access token cũ hỏng ngay, client tự làm mới. ⏳ M7: `gitleaks` trong CI, nhận nhiều khóa cùng lúc khi xoay.

## 6. Quyền riêng tư

- Shop không có cookie analytics/marketing nào nên chưa có banner đồng ý (OBS-27); thêm thì phải có banner trước, mặc định tắt.
- PII (email, SĐT, địa chỉ) không ghi log; kể cả gián tiếp: `logServerErrorDetail: false` để lỗi trùng khóa của PostgreSQL không kéo email vào log (AUTH-01). Danh sách đơn cho nhân viên không hiện email; chi tiết đơn thì hiện đủ để giao hàng.
- ⏳ Chưa có xóa tài khoản (ẩn danh hóa dữ liệu cá nhân, giữ đơn cho kế toán); bắt buộc trước khi có người dùng thật ([lộ trình](sprints/roadmap-m6b-m9.md)).
