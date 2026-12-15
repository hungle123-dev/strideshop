# 10 — DevOps và triển khai

| | |
|---|---|
| **Đọc trước** | [G1.03 Branching & commit](file:///D:/LearningSE/Lessons/gd1-cong-cu/03-branching-commit.md), [G1.05 CI](file:///D:/LearningSE/Lessons/gd1-cong-cu/05-ci.md), [G6.01 Docker](file:///D:/LearningSE/Lessons/gd6-devops/01-docker.md), [G6.02 CI/CD](file:///D:/LearningSE/Lessons/gd6-devops/02-ci-cd.md), [G6.03 Môi trường & 12-Factor](file:///D:/LearningSE/Lessons/gd6-devops/03-moi-truong-12factor.md), [G6.04 Cloud](file:///D:/LearningSE/Lessons/gd6-devops/04-cloud.md), [G6.05 K8s & Terraform](file:///D:/LearningSE/Lessons/gd6-devops/05-kubernetes-terraform.md), [G6.06 Chiến lược deploy](file:///D:/LearningSE/Lessons/gd6-devops/06-chien-luoc-deploy.md) |

## 1. Quy trình Git

- **Trunk-based**: `main` luôn deploy được; nhánh ngắn `feat/CART-02-add-to-cart`, `fix/…`, sống ≤ 2 ngày.
- **Conventional Commits**: `feat(cart): add item with quantity limit (FR-CART-01)`.
- Gộp PR bằng **rebase** (`gh pr merge --rebase`): lịch sử `main` thẳng, giữ nguyên từng commit — nên mỗi commit trong PR phải gọn và đúng Conventional Commits. PR template có checklist DoD.
- **Bảo vệ `main`** (INF-04): branch protection/Rulesets của GitHub không có cho repo private gói Free (API trả 403), nên dùng hook local `.githooks/pre-push` thay thế — chặn push, force push và xóa `main`; nhánh feature và tag vẫn push bình thường. Bật bằng `git config core.hooksPath .githooks` sau khi clone. Giới hạn: chỉ có tác dụng trên máy đã bật, bỏ qua được bằng `--no-verify`, không bắt buộc CI xanh trước khi gộp (vẫn là quy trình tự tuân theo). Nếu repo chuyển public hoặc lên GitHub Pro, bật branch protection: bắt buộc PR, check `verify` + `mutation` xanh, lịch sử thẳng, cấm force push/xóa, áp cả admin.
- **Dependabot** (`.github/dependabot.yml`): mỗi thứ Hai, Maven (`/backend`) và GitHub Actions; bản minor/patch gộp chung một PR cho mỗi hệ sinh thái, bản major tách PR riêng để xem kỹ.
- Workflow CI **không lọc `paths` cho PR**: check bắt buộc mà không chạy sẽ làm PR chỉ sửa docs bị treo ở trạng thái chờ mãi.
- **SemVer** + tag `v0.3.0` khi xong mỗi mốc; CHANGELOG viết tay theo Keep a Changelog (có thể chuyển sang release-please khi số PR tăng).

## 2. Môi trường

| Môi trường | Mục đích | Hạ tầng gợi ý (chi phí ~0) | Dữ liệu |
|---|---|---|---|
| `local` | Phát triển | Docker Compose | Seed giả |
| `test` (CI) | Test tự động | GitHub Actions + Testcontainers | Tạo/xóa mỗi lần chạy |
| `staging` | Demo, E2E, load test nhẹ. Đặt sau basic auth tới khi M7 có khóa đăng nhập và rate limit (M4 plan Q-3); trừ `/api/v1/webhooks/**` để cổng thanh toán gọi được | Frontend: Vercel; Backend: Render / Fly.io / Railway / VPS nhỏ; DB: Neon / Supabase Postgres; Redis: Upstash | Seed giả |
| `prod` (tùy chọn) | Portfolio công khai | Như staging hoặc 1 VPS + Docker Compose + Caddy | Seed giả |

Cấu hình theo **12-factor**: mọi khác biệt giữa môi trường nằm trong biến môi trường (`SPRING_DATASOURCE_URL`, `STRIPE_SECRET_KEY`, `JWT_PRIVATE_KEY`, `STRIPE_PUBLISHABLE_KEY`…), cùng một image chạy mọi nơi.

Biến cho đăng nhập (AUTH-02):

| Biến | Dùng để | Để trống |
|---|---|---|
| `JWT_PRIVATE_KEY` | Khóa RSA ký access token, PKCS#8 PEM, ít nhất 2048 bit. **Mọi instance phải cùng một khóa** | App không khởi động. Profile `local` và test tự sinh khóa mỗi lần chạy |
| `AUTH_ALLOWED_ORIGINS` | Địa chỉ của web, cách nhau bằng dấu phẩy | `http://localhost:3000` |
| `BOOTSTRAP_STAFF_EMAIL`, `BOOTSTRAP_STAFF_PASSWORD` | Tạo tài khoản nhân viên đầu tiên lúc khởi động nếu email chưa có | Không tạo |
| `BOOTSTRAP_STAFF_ROLE` | Vai trò của tài khoản đó: `STAFF` hoặc `ADMIN` (M5 plan D-8). Email đã có tài khoản thì giữ nguyên vai trò cũ, chỉ ghi cảnh báo `account.first-staff.not-created`; giá trị khác thì app không khởi động | `STAFF` |
| `STRIDESHOP_WEB_COOKIESECURE` | Cờ `Secure` của mọi cookie (review M4 R-2). Chỉ đặt `false` khi chạy `http://localhost`: profile `local`, test và E2E đã tự đặt | `true` |

Biến cho email quên mật khẩu (AUTH-03, M4 plan D-12). Mặc định trỏ vào Mailpit của compose, nên máy dev không cần đặt gì:

| Biến | Dùng để | Để trống |
|---|---|---|
| `MAIL_HOST`, `MAIL_PORT` | Máy chủ SMTP | `localhost`, `1025` (Mailpit) |
| `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS` | Đăng nhập SMTP của nhà cung cấp (bật cả hai cờ `true`) | Không đăng nhập, không TLS |
| `MAIL_FROM` | Người gửi | `StrideShop <no-reply@strideshop.local>` |
| `WEB_BASE_URL` | Địa chỉ web; link trong email là địa chỉ này + `/reset-password#token=…`. Không bao giờ lấy từ header `Host` | `http://localhost:3000` |

Gửi mail lỗi chỉ ghi log `password.reset-mail.failed` (khách bấm gửi lại), không làm request lỗi. Máy chủ mail ngừng cũng không làm `/actuator/health` báo `DOWN` (`management.health.mail.enabled: false`): cửa hàng vẫn bán được khi không có email. Ở `backend/.env`, để các dòng `MAIL_*` **bị comment**: dòng `MAIL_HOST=` trống ghi đè mặc định thành chuỗi rỗng.

Tạo khóa: `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048`. Đổi khóa thì mọi access token đang có hỏng ngay, trình duyệt tự đổi bằng refresh token nên khách không phải đăng nhập lại.

## 3. Docker Compose

Hai file ở `infra/docker/`, chạy từ gốc repo:

| File | Chạy gì | Dùng khi |
|---|---|---|
| [`docker-compose.yml`](../infra/docker/docker-compose.yml) | `postgres` (cổng máy `55432`), `mailpit` (SMTP `1025`, hộp thư http://localhost:8025) | Dev thường ngày: backend chạy từ IDE hoặc `./mvnw spring-boot:run` (debug được), web chạy `pnpm dev` |
| [`docker-compose.stack.yml`](../infra/docker/docker-compose.stack.yml) (INF-08) | `postgres`, `backend`, `frontend` từ image, `nginx` (http://localhost:8088), `mailpit` | Thử trên máy đúng cách staging chạy: image vừa build, trình duyệt chỉ thấy nginx |

```bash
docker compose -f infra/docker/docker-compose.stack.yml up -d --build   # lần đầu seed 1.500 sản phẩm
docker compose -f infra/docker/docker-compose.stack.yml down            # thêm -v để xóa DB
```

Trong compose stack, nginx ([`nginx/stack.conf`](../infra/docker/nginx/stack.conf)) chuyển `/api/v1/*` tới backend, còn lại tới web (M5 plan D-3); `/actuator`, Swagger không ra ngoài. DB không mở cổng ra máy. Cookie giữ mặc định `Secure` như staging (trình duyệt nhận cookie `Secure` từ `http://localhost`). Muốn thử thẻ Stripe thật thì đặt `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `STRIPE_PUBLISHABLE_KEY` trong shell trước khi `up`. Chưa có (INF-10, ADM-02): HTTPS + certbot, basic auth, lưu ảnh (SeaweedFS).

Thêm dần theo mốc: SeaweedFS khi có upload ảnh (ADM-02); Redis khi có rate limit (M7); broker, OpenSearch (M6); Prometheus, Grafana (M8).

## 4. Image (INF-08)

**Backend** — [`backend/Dockerfile`](../backend/Dockerfile) (M5 plan D-1):

- Hai stage: `eclipse-temurin:21-jdk-alpine` build jar (thư viện Maven nằm trong cache mount của BuildKit, không vào layer), rồi `java -Djarmode=tools … extract --layers --launcher` tách jar thành 4 layer xếp từ ít đổi tới hay đổi (`dependencies`, `spring-boot-loader`, `snapshot-dependencies`, `application`): bản chỉ sửa code chỉ phải đẩy lại layer cuối.
- Runtime `eclipse-temurin:21-jre-alpine`, user `app` (không phải root), `-XX:MaxRAMPercentage=75`, `HEALTHCHECK` gọi `/actuator/health/liveness` bằng `wget` của busybox. Không dùng distroless vì không có shell thì không có `HEALTHCHECK`, mà staging chạy Docker Compose chứ không có probe của Kubernetes.
- Test, format, coverage không chạy trong lúc build image: CI đã chạy ở job `verify`.

**Frontend** — [`frontend/Dockerfile`](../frontend/Dockerfile) (M5 plan D-2):

- Ba stage `node:22-alpine`: cài thư viện (`pnpm install --frozen-lockfile`, kiểu API sinh từ `openapi.json` đã commit), `pnpm build` với `output: 'standalone'`, runtime chỉ chép `.next/standalone`, `.next/static`, `public`; chạy bằng user `node`.
- **Build một lần, chạy mọi môi trường**: không biến nào của môi trường bị ghi vào lúc build. `API_INTERNAL_URL`, `SITE_URL`, `STRIPE_PUBLISHABLE_KEY` đọc lúc chạy (key Stripe: trang thanh toán đọc ở server sau `connection()` rồi truyền xuống, không dùng `NEXT_PUBLIC_*`). Rewrite `/api/v1/*` trong `next.config.ts` vẫn bị ghi lúc build nên image không dựa vào nó: nginx chuyển `/api/v1/*` thẳng tới backend; rewrite chỉ phục vụ `pnpm dev` và E2E.

`.dockerignore` của cả hai loại `.env`, `.env.*` (giữ `.env.example`): secret của máy dev không bao giờ vào image.

## 5. CI/CD pipeline (GitHub Actions)

```
PR mở / push nhánh
  ├─ backend: build → unit test → integration test (Testcontainers) → JaCoCo → ArchUnit → SpotBugs
  ├─ frontend: install → lint → typecheck → vitest → build
  ├─ e2e: PostgreSQL trống + backend jar + frontend bản production → Playwright (QA-02)
  ├─ security: gitleaks → dependency scan (Trivy/OWASP DC) → CodeQL
  └─ (tùy chọn) preview deploy frontend (Vercel)

Merge vào main
  ├─ build & push Docker image  ghcr.io/<user>/strideshop-api:<git-sha>
  ├─ deploy staging (migration Flyway chạy lúc khởi động hoặc job riêng)
  ├─ smoke test (GET /actuator/health, GET /api/v1/products)
  ├─ E2E Playwright trên staging
  └─ Lighthouse CI

Tag v*.*.*
  └─ deploy prod (cần approve thủ công qua GitHub Environment)
```

```yaml
# .github/workflows/backend.yml (rút gọn)
name: backend
on:
  pull_request:                       # mọi PR (check bắt buộc)
  push: { branches: [main], paths: ["backend/**"] }
jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: "21", cache: maven }
      - run: ./mvnw -B verify          # unit + IT (Testcontainers dùng Docker có sẵn trên runner)
        working-directory: backend
      - uses: actions/upload-artifact@v4
        if: always()
        with: { name: reports, path: backend/target/site/jacoco }
```

## 6. Chiến lược deploy & rollback

| Kỹ thuật | Áp dụng |
|---|---|
| Rolling / Blue-green | Nền tảng PaaS thường có sẵn; với VPS dùng 2 container + Caddy/Nginx chuyển upstream |
| Migration tương thích ngược | Expand → deploy code → contract (không xóa cột trong cùng release đổi code) |
| Feature flag | Bật tắt Drop, mã giảm giá, OpenSearch (Togglz hoặc bảng `feature_flag` đơn giản) |
| Rollback | Deploy lại image SHA trước đó (≤ 5 phút, NFR-OPS-01); migration không rollback, chỉ tiến |
| Graceful shutdown | `server.shutdown=graceful`, readiness probe về `OUT_OF_SERVICE` trước khi tắt |

## 7. Kubernetes & Terraform (M9, tùy chọn)

- Manifests: `Deployment` (2 replica api), `Service`, `Ingress`, `HorizontalPodAutoscaler` (CPU 70%), `ConfigMap`, `Secret`, liveness/readiness probe từ Actuator.
- Chạy thử bằng `kind` hoặc `k3d` trên máy, không cần cloud.
- Terraform: mô tả hạ tầng cloud (DB, bucket, DNS) để tạo lại được từ đầu.
