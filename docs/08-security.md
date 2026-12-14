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
  A->>DB: tìm user, BCrypt.verify
  A->>DB: lưu refresh_token (hash SHA-256, family_id, expires_at)
  A-->>B: 200 {accessToken (JWT 15')} + Set-Cookie refresh=...; HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth
  Note over B: accessToken giữ trong bộ nhớ JS
  B->>A: GET /me (Authorization: Bearer ...)
  B->>A: POST /auth/refresh (cookie)
  A->>DB: refresh hợp lệ? → thu hồi cái cũ, cấp cái mới (rotation)
  alt refresh đã bị dùng rồi (reuse detection)
    A->>DB: thu hồi cả family → buộc đăng nhập lại
  end
```

| Mục | Quyết định |
|---|---|
| Hash mật khẩu | BCrypt cost 12 (`DelegatingPasswordEncoder` để đổi thuật toán sau). Băm **ngoài transaction**: mất hàng trăm ms, giữ kết nối DB trong lúc đó là cạn pool. Băm ở **nhóm thread thật riêng** (nửa số nhân CPU), không trên virtual thread của request: virtual thread không bị ép nhường, nhiều người đăng ký cùng lúc sẽ chiếm hết CPU của mọi request khác (AUTH-01) |
| Access token | JWT ký **RS256/EdDSA** (khóa bất đối xứng), 15 phút, claims: `sub`, `roles`, `iat`, `exp`, `jti` |
| Refresh token | Chuỗi ngẫu nhiên 256-bit, lưu **hash** trong DB, xoay vòng mỗi lần dùng, phát hiện dùng lại |
| Logout | Thu hồi refresh token; access token tự hết hạn sau ≤ 15 phút |
| Khóa tài khoản (M7) | 5 lần sai / 15 phút (FR-ACC-03) + rate limit theo IP. Trước đó staging (M5) đặt sau basic auth (M4 plan Q-3) |
| Quên mật khẩu | Token một lần, lưu hash, 30 phút, vô hiệu hóa mọi refresh token sau khi đổi |
| OAuth2 (M7) | Spring Security OAuth2 Client với Google, liên kết theo email đã xác thực |

## 2. Phân quyền (Authorization)

**RBAC** cho chức năng + **kiểm tra sở hữu** (ownership — một dạng ABAC) cho dữ liệu.

| Quyền | ANONYMOUS | CUSTOMER | STAFF | ADMIN |
|---|---|---|---|---|
| Xem catalog | ✅ | ✅ | ✅ | ✅ |
| Giỏ, checkout | ✅ | ✅ | ✅ | ✅ |
| Xem/hủy đơn của **mình** | (qua mã + email) | ✅ | — | — |
| Xem/xử lý mọi đơn | — | — | ✅ | ✅ |
| CRUD catalog, tồn kho, khuyến mãi | — | — | — | ✅ |

```java
@Bean
SecurityFilterChain api(HttpSecurity http) throws Exception {
  return http
      .csrf(csrf -> csrf.ignoringRequestMatchers("/api/v1/webhooks/**"))   // xem mục 3 về CSRF
      .sessionManagement(s -> s.sessionCreationPolicy(STATELESS))
      .authorizeHttpRequests(a -> a
          .requestMatchers(HttpMethod.GET, "/api/v1/products/**", "/api/v1/categories/**").permitAll()
          .requestMatchers("/api/v1/auth/**", "/api/v1/cart/**", "/api/v1/checkout/**",
                           "/api/v1/order-tracking", "/api/v1/webhooks/**").permitAll()
          .requestMatchers("/api/v1/admin/orders/**").hasAnyRole("STAFF", "ADMIN")
          .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
          .anyRequest().authenticated())
      .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
      .build();
}
```

Kiểm tra sở hữu đặt ở **tầng application**, không chỉ ở controller:
`orderRepository.findByNumberAndCustomerId(number, currentUser.id())` → không thấy thì 404 (chống IDOR).

## 3. OWASP Top 10 — checklist áp dụng

| Rủi ro | Biện pháp trong StrideShop |
|---|---|
| A01 Broken Access Control | Ownership check, test IDOR tự động (user A đọc đơn user B → 404), admin route tách prefix |
| A02 Cryptographic Failures | HTTPS bắt buộc + HSTS; BCrypt; không tự viết crypto; secret không nằm trong repo |
| A03 Injection | JPA/parameter binding; không nối chuỗi SQL; sort field dùng whitelist enum |
| A04 Insecure Design | Threat model (mục 4), tính giá ở server, reserve tồn kho, giới hạn số lượng |
| A05 Security Misconfiguration | Tắt Swagger/Actuator nhạy cảm ở prod; error không lộ stack trace; security headers |
| A06 Vulnerable Components | Dependabot/Renovate, OWASP Dependency-Check hoặc Trivy trong CI, fail nếu High/Critical |
| A07 Auth Failures | Lockout, rate limit, refresh rotation, thông báo lỗi đăng nhập chung chung |
| A08 Software & Data Integrity | Xác thực chữ ký webhook Stripe; pin version GitHub Actions bằng SHA; SBOM (CycloneDX) |
| A09 Logging & Monitoring Failures | Log sự kiện bảo mật (login fail, đổi mật khẩu, thao tác admin), alert khi bất thường |
| A10 SSRF | Không fetch URL do người dùng nhập; upload ảnh qua presigned URL thay vì server tải hộ |

**CSRF**: API dùng Bearer token trong header → không bị CSRF. Riêng các endpoint dựa vào **cookie** (`/auth/refresh`, giỏ hàng guest `cart_id`) cần: `SameSite`, kiểm tra header `Origin`, hoặc double-submit token.

**Security headers** (Next.js + Nginx): `Content-Security-Policy` (cho phép `js.stripe.com`), `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy`.

## 4. Threat model (STRIDE) — luồng Checkout

```
[Browser] ──HTTPS──► [Next.js] ──► [API] ──► [PostgreSQL]
     │                               │  ▲
     └──────► [Stripe.js] ──► [Stripe] ──webhook──┘
  Ranh giới tin cậy: Internet | Hạ tầng của ta | Bên thứ ba
```

| STRIDE | Mối đe dọa | Giảm thiểu |
|---|---|---|
| **S**poofing | Giả webhook Stripe để đánh dấu đơn đã trả | Xác thực `Stripe-Signature` (HMAC) + đối chiếu số tiền/orderId với PaymentIntent |
| **T**ampering | Sửa giá trong request | Server tự tính giá, request không chứa giá |
| **R**epudiation | Admin chỉnh tồn kho rồi chối | `inventory_movement` + audit log có actor |
| **I**nformation disclosure | Dò đơn người khác qua `order-tracking` | Bắt buộc mã đơn + email, rate limit, phản hồi giống nhau |
| **I**nformation disclosure | Lộ số tồn kho chính xác | API công khai chỉ trả `IN_STOCK/LOW/OUT` |
| **D**enial of service | Bot spam reserve để "khóa" hết hàng | Rate limit, giới hạn 5/SKU, reservation 15', (M8) CAPTCHA của nhà cung cấp ở bước Drop |
| **E**levation of privilege | Customer gọi `/admin/**` | RBAC ở filter chain + test phân quyền |

## 5. Quản lý secret

| Môi trường | Cách |
|---|---|
| Local | File `.env` (trong `.gitignore`), `.env.example` có key giả |
| CI | GitHub Actions Secrets / Environments |
| Cloud | Secret manager của nhà cung cấp hoặc biến môi trường nền tảng |

Cài `gitleaks` vào pre-commit và CI. Khóa ký JWT xoay vòng được (JWKS có nhiều `kid`).

## 6. Quyền riêng tư

- Consent banner: mặc định **tắt** analytics/marketing cookie cho tới khi người dùng đồng ý (OBS-27).
- PII (email, SĐT, địa chỉ) không ghi log; kể cả gián tiếp: `logServerErrorDetail: false` để lỗi trùng khóa của PostgreSQL không kéo email vào log (AUTH-01); trang admin mask một phần.
- Cho phép người dùng xóa tài khoản: ẩn danh hóa dữ liệu cá nhân, giữ đơn hàng cho kế toán.
