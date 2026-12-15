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

Cấu hình theo **12-factor**: mọi khác biệt giữa môi trường nằm trong biến môi trường (`SPRING_DATASOURCE_URL`, `STRIPE_SECRET_KEY`, `JWT_PRIVATE_KEY`, `NEXT_PUBLIC_STRIPE_PK`…), cùng một image chạy mọi nơi.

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

## 3. Docker Compose (local)

Đã có: [`infra/docker/docker-compose.yml`](../infra/docker/docker-compose.yml) với `postgres` (CAT-01) và `mailpit` (AUTH-03: SMTP ở `localhost:1025`, hộp thư xem ở http://localhost:8025; đổi cổng bằng `MAILPIT_SMTP_PORT`, `MAILPIT_UI_PORT`). Các service còn lại dưới đây thêm dần theo mốc (Redis, MinIO, `api`, `web`).

```yaml
# infra/docker/docker-compose.yml
services:
  postgres:
    image: postgres:16-alpine
    environment: { POSTGRES_DB: strideshop, POSTGRES_USER: app, POSTGRES_PASSWORD: app }
    ports: ["${POSTGRES_PORT:-55432}:5432"]   # 55432: tránh trùng PostgreSQL cài sẵn trên máy
    volumes: [pgdata:/var/lib/postgresql/data]
    healthcheck: { test: ["CMD-SHELL", "pg_isready -U app"], interval: 5s, retries: 10 }
  redis:
    image: redis:7-alpine
    ports: ["6379:6379"]
  minio:
    image: minio/minio
    command: server /data --console-address ":9001"
    environment: { MINIO_ROOT_USER: minio, MINIO_ROOT_PASSWORD: minio12345 }
    ports: ["9000:9000", "9001:9001"]
  mailpit:
    image: axllent/mailpit:v1.27
    ports: ["${MAILPIT_SMTP_PORT:-1025}:1025", "${MAILPIT_UI_PORT:-8025}:8025"]
  api:
    build: ../../backend
    env_file: ../../.env
    depends_on: { postgres: { condition: service_healthy }, redis: { condition: service_started } }
    ports: ["8080:8080"]
  web:
    build: ../../frontend
    environment: { API_INTERNAL_URL: http://api:8080 }
    ports: ["3000:3000"]
  # M6+: prometheus, grafana, opensearch, rabbitmq
volumes: { pgdata: {} }
```

Dev thường ngày: chạy `postgres redis minio mailpit` bằng Compose, còn `api` chạy từ IDE (debug được), `web` chạy `pnpm dev`.

## 4. Dockerfile backend (multi-stage)

```dockerfile
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw -q dependency:go-offline
COPY src src
RUN ./mvnw -q package -DskipTests && java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /app/extracted/dependencies/ ./
COPY --from=build /app/extracted/spring-boot-loader/ ./
COPY --from=build /app/extracted/snapshot-dependencies/ ./
COPY --from=build /app/extracted/application/ ./
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "org.springframework.boot.loader.launch.JarLauncher"]
```

Frontend: `output: "standalone"` trong `next.config.ts` để image nhỏ.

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
