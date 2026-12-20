# 10 — DevOps và triển khai

| | |
|---|---|
| **Đọc trước** | [G1.03 Branching & commit](file:///D:/LearningSE/Lessons/gd1-cong-cu/03-branching-commit.md), [G1.05 CI](file:///D:/LearningSE/Lessons/gd1-cong-cu/05-ci.md), [G6.01 Docker](file:///D:/LearningSE/Lessons/gd6-devops/01-docker.md), [G6.02 CI/CD](file:///D:/LearningSE/Lessons/gd6-devops/02-ci-cd.md), [G6.03 Môi trường & 12-Factor](file:///D:/LearningSE/Lessons/gd6-devops/03-moi-truong-12factor.md), [G6.04 Cloud](file:///D:/LearningSE/Lessons/gd6-devops/04-cloud.md), [G6.05 K8s & Terraform](file:///D:/LearningSE/Lessons/gd6-devops/05-kubernetes-terraform.md), [G6.06 Chiến lược deploy](file:///D:/LearningSE/Lessons/gd6-devops/06-chien-luoc-deploy.md) |

## 1. Quy trình Git

- **Trunk-based**: `main` luôn deploy được; nhánh ngắn `feat/CART-02-add-to-cart`, `fix/…`, sống ≤ 2 ngày.
- **Conventional Commits**: `feat(cart): add item with quantity limit (FR-CART-01)`.
- Gộp PR bằng **rebase** (`gh pr merge --rebase`): lịch sử `main` thẳng, giữ nguyên từng commit — nên mỗi commit trong PR phải gọn và đúng Conventional Commits. PR template có checklist DoD.
- **Bảo vệ `main`** (REPO-01, TD-04): branch protection của GitHub, có từ khi repo public. Bắt buộc PR, sáu check `backend-verify`, `mutation`, `backend-image`, `frontend-verify`, `frontend-image`, `guest-journeys` xanh, lịch sử thẳng, cấm force push và xóa, áp cả admin. GitHub nhận check theo **tên job**, nên đổi tên job thì phải đổi cả cấu hình này, không thì PR chờ mãi. Hook `.githooks/pre-push` vẫn giữ để báo sớm ở máy dev (`git config core.hooksPath .githooks` sau khi clone).
- **Dependabot** (`.github/dependabot.yml`): mỗi thứ Hai, Maven (`/backend`) và GitHub Actions; bản minor/patch gộp chung một PR cho mỗi hệ sinh thái, bản major tách PR riêng để xem kỹ.
- Workflow CI **chạy ở mọi PR, không lọc `paths`** (REPO-01), kể cả PR chỉ sửa docs: check bắt buộc mà không chạy sẽ treo PR ở trạng thái chờ mãi. Push lên `main` vẫn lọc `paths`: phần nào đổi thì build và deploy phần đó.
- **Mỗi story một PR** (chốt 2026-12-17). Sửa nhỏ liên quan nhau gom vào một PR, mỗi việc một commit; docs đi cùng PR của story; việc đang dở thì kiểm ở máy dev, xong mới push. Lỗi nặng trên staging thì PR riêng, gộp ngay. Gộp vào `main` là tự deploy staging.
- **SemVer** + tag `v0.3.0` khi xong mỗi mốc; CHANGELOG viết tay theo Keep a Changelog (có thể chuyển sang release-please khi số PR tăng).

## 2. Môi trường

| Môi trường | Mục đích | Hạ tầng | Dữ liệu |
|---|---|---|---|
| `local` | Phát triển | App chạy trực tiếp (`spring-boot:run`, `pnpm dev`), PostgreSQL, RabbitMQ và Mailpit trong Docker Compose. Thử từ image: `docker-compose.stack.yml` (§3) | Seed giả |
| `test` (CI) | Test tự động | GitHub Actions + Testcontainers | Tạo/xóa mỗi lần chạy |
| `staging` (M5, INF-10) | Demo, E2E, load test nhẹ. Trang cửa hàng, admin mở công khai từ 2026-12-19 (có rate limit đăng nhập, đặt đơn của REV-08); chỉ `/mail` và readiness còn sau basic auth. `/api/v1/**` không qua basic auth (M5 plan D-7) | Một VPS nhỏ chạy Docker Compose, log JSON: nginx (HTTPS bằng certbot), backend và frontend kéo từ GHCR theo digest, PostgreSQL, RabbitMQ, Mailpit ở `/mail`. Ảnh ở Cloudflare R2 (ADM-02). Chưa có Redis (M7, M8). Cách dựng và vận hành: [runbook staging](runbooks/staging.md) | Seed giả |
| `prod` (tùy chọn, chưa làm ở M5) | Portfolio công khai | Như staging; deploy **cùng digest đã chạy ở staging**, cần người bấm duyệt (GitHub Environment) | Seed giả |

Cấu hình theo **12-factor**: mọi khác biệt giữa môi trường nằm trong biến môi trường (`SPRING_DATASOURCE_URL`, `STRIPE_SECRET_KEY`, `JWT_PRIVATE_KEY`, `STRIPE_PUBLISHABLE_KEY`…), cùng một image chạy mọi nơi.

Biến cho đăng nhập (AUTH-02):

| Biến | Dùng để | Để trống |
|---|---|---|
| `JWT_PRIVATE_KEY` | Khóa RSA ký access token, PKCS#8 PEM, ít nhất 2048 bit. **Mọi instance phải cùng một khóa** | App không khởi động. Profile `local` và test tự sinh khóa mỗi lần chạy |
| `AUTH_ALLOWED_ORIGINS` | Địa chỉ của web, cách nhau bằng dấu phẩy | `http://localhost:3000` |
| `BOOTSTRAP_STAFF_EMAIL`, `BOOTSTRAP_STAFF_PASSWORD` | Tạo tài khoản nhân viên đầu tiên lúc khởi động nếu email chưa có | Không tạo |
| `BOOTSTRAP_STAFF_ROLE` | Vai trò của tài khoản đó: `STAFF` hoặc `ADMIN` (M5 plan D-8). Email đã có tài khoản thì giữ nguyên vai trò cũ, chỉ ghi cảnh báo `account.first-staff.not-created`; giá trị khác thì app không khởi động | `STAFF` |
| `STRIDESHOP_WEB_COOKIESECURE` | Cờ `Secure` của mọi cookie (review M4 R-2). Chỉ đặt `false` khi chạy `http://localhost`: profile `local`, test và E2E đã tự đặt | `true` |

Biến cho ảnh sản phẩm (ADM-02). Profile `local` đã trỏ vào SeaweedFS của compose, nên máy dev không cần đặt gì:

| Biến | Dùng để | Để trống |
|---|---|---|
| `IMAGE_S3_ENDPOINT`, `IMAGE_S3_BUCKET` | Kho ảnh, API S3 (R2: `https://<account-id>.r2.cloudflarestorage.com`) | Cửa hàng vẫn chạy; tải ảnh lên trả 503 |
| `IMAGE_S3_ACCESS_KEY_ID`, `IMAGE_S3_SECRET_ACCESS_KEY` | Key đọc ghi của riêng bucket đó | Như trên |
| `IMAGE_S3_UPLOAD_ENDPOINT` | Địa chỉ kho mà **trình duyệt** thấy, khi khác với backend (`docker-compose.stack.yml`) | Như `IMAGE_S3_ENDPOINT` |
| `IMAGE_S3_REGION` | Vùng của bucket | `auto` (R2) |
| `IMAGE_ORIGIN_URL` (frontend) | Địa chỉ đọc công khai của bucket, web lấy ảnh từ đây | `http://localhost:8333/strideshop-images` |

Bucket cần: ai cũng đọc được file nhưng không liệt kê được, và CORS cho phép `PUT` từ origin của web.

Biến cho RabbitMQ (EVT-02, [ADR-0015](adr/0015-rabbitmq-after-outbox.md)). Mặc định trỏ vào RabbitMQ của compose, nên máy dev không cần đặt gì:

| Biến | Dùng để | Để trống |
|---|---|---|
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | Địa chỉ broker | `localhost`, `5672` |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | Đăng nhập | `app`, `app` |

Không nối được thì app vẫn khởi động, `/actuator/health` vẫn `UP`, khách vẫn đặt được đơn; việc sau đơn chờ trong outbox.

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

Hai file ở `infra/docker/`, chạy từ gốc repo (compose của staging nằm riêng ở [`infra/staging/`](../infra/staging/), xem [runbook](runbooks/staging.md)):

| File | Chạy gì | Dùng khi |
|---|---|---|
| [`docker-compose.yml`](../infra/docker/docker-compose.yml) | `postgres` (cổng máy `55432`), `mailpit` (SMTP `1025`, hộp thư http://localhost:8025), `seaweedfs` (kho ảnh S3 ở `8333`), `rabbitmq` (`5672`, xem queue ở http://localhost:15672, `app`/`app`) | Dev thường ngày: backend chạy từ IDE hoặc `./mvnw spring-boot:run` (debug được), web chạy `pnpm dev` |
| [`docker-compose.stack.yml`](../infra/docker/docker-compose.stack.yml) (INF-08) | `postgres`, `backend`, `frontend` từ image, `nginx` (http://localhost:8088), `mailpit`, `seaweedfs` (cổng `8334`), `rabbitmq` | Thử trên máy đúng cách staging chạy: image vừa build, trình duyệt chỉ thấy nginx |

```bash
docker compose -f infra/docker/docker-compose.stack.yml up -d --build   # lần đầu seed 1.500 sản phẩm
docker compose -f infra/docker/docker-compose.stack.yml down            # thêm -v để xóa DB
```

Trong compose stack, nginx ([`nginx/stack.conf`](../infra/docker/nginx/stack.conf)) chuyển `/api/v1/*` tới backend, còn lại tới web (M5 plan D-3); `/actuator`, Swagger không ra ngoài. DB không mở cổng ra máy. Cookie giữ mặc định `Secure` như staging (trình duyệt nhận cookie `Secure` từ `http://localhost`). Muốn thử thẻ Stripe thật thì đặt `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `STRIPE_PUBLISHABLE_KEY` trong shell trước khi `up`. HTTPS, basic auth chỉ có ở staging; lưu ảnh (SeaweedFS) thêm ở ADM-02.

`hostname: rabbitmq` trong các file compose là bắt buộc: RabbitMQ đặt tên thư mục dữ liệu theo tên máy, để Docker sinh tên ngẫu nhiên thì container mới không thấy dữ liệu cũ.

Thêm dần theo mốc: agent-service (AI-1); Redis khi có rate limit (M7); Prometheus, Grafana (M8).

## 4. Image (INF-08)

**Backend** — [`backend/Dockerfile`](../backend/Dockerfile) (M5 plan D-1):

- Hai stage: `eclipse-temurin:21-jdk-alpine` build jar (thư viện Maven nằm trong cache mount của BuildKit, không vào layer), rồi `java -Djarmode=tools … extract --layers --launcher` tách jar thành 4 layer xếp từ ít đổi tới hay đổi (`dependencies`, `spring-boot-loader`, `snapshot-dependencies`, `application`): bản chỉ sửa code chỉ phải đẩy lại layer cuối.
- Runtime `eclipse-temurin:21-jre-alpine`, user `app` (không phải root), `-XX:MaxRAMPercentage=75`, `HEALTHCHECK` gọi `/actuator/health/liveness` bằng `wget` của busybox. Không dùng distroless vì không có shell thì không có `HEALTHCHECK`, mà staging chạy Docker Compose chứ không có probe của Kubernetes.
- Test, format, coverage không chạy trong lúc build image: CI đã chạy ở job `verify`.

**Frontend** — [`frontend/Dockerfile`](../frontend/Dockerfile) (M5 plan D-2):

- Ba stage `node:22-alpine`: cài thư viện (`pnpm install --frozen-lockfile`, kiểu API sinh từ `openapi.json` đã commit), `pnpm build` với `output: 'standalone'`, runtime chỉ chép `.next/standalone`, `.next/static`, `public`; chạy bằng user `node`.
- **Build một lần, chạy mọi môi trường**: không biến nào của môi trường bị ghi vào lúc build. `API_INTERNAL_URL`, `SITE_URL`, `IMAGE_ORIGIN_URL`, `STRIPE_PUBLISHABLE_KEY` đọc lúc chạy (key Stripe: trang thanh toán đọc ở server sau `connection()` rồi truyền xuống, không dùng `NEXT_PUBLIC_*`). Rewrite `/api/v1/*` trong `next.config.ts` vẫn bị ghi lúc build nên image không dựa vào nó: nginx chuyển `/api/v1/*` thẳng tới backend; rewrite chỉ phục vụ `pnpm dev` và E2E.

`.dockerignore` của cả hai loại `.env`, `.env.*` (giữ `.env.example`): secret của máy dev không bao giờ vào image.

## 5. CI/CD pipeline (GitHub Actions)

Nói ngắn: Dockerfile (§4) là công thức đóng gói app. Pipeline là GitHub tự làm theo công thức đó mỗi khi code đổi, thay vì làm tay trên máy dev:

1. **PR**: chạy test, và thử đóng gói image (không cất đi đâu). Dockerfile sai thì PR đỏ, không lọt vào `main`.
2. **Gộp vào `main`**: chạy lại test; xanh thì đóng gói image **một lần** và cất vào kho image của GitHub (GHCR), gắn nhãn bằng mã commit.
3. Ngay sau đó, trên đúng image vừa cất: **chạy thử** (app có khởi động và trả lời không) và **quét bảo mật** (có thư viện nào dính lỗ hổng nghiêm trọng đã có bản vá không). Một trong hai đỏ thì image đó không được deploy.
4. (INF-10) Server staging kéo đúng image đã qua bước 3 về chạy. Image không bao giờ được build lại trên server.

Ba workflow ở `.github/workflows/`, PR nào cũng chạy cả ba, `main` chỉ chạy workflow của phần bị đổi (§5.2):

```
PR (cả ba workflow, mọi PR)
  ├─ backend.yml   verify (format, unit, IT, ArchUnit, JaCoCo) → image: build, KHÔNG đẩy ║ mutation (PIT)
  ├─ frontend.yml  verify (lint, format, typecheck, vitest, build)               →  image: build, KHÔNG đẩy
  └─ e2e.yml       PostgreSQL trống + backend jar + frontend bản production → Playwright (QA-02)

Push lên main (backend.yml khi đổi backend/**, frontend.yml khi đổi frontend/**)
  verify  →  image: build MỘT lần, đẩy ghcr.io/<owner>/strideshop-{backend,frontend}:sha-<commit>
                              ├─ smoke: chạy đúng digest đó (backend với PostgreSQL trống), health + một request, không chạy bằng root
                              └─ scan:  Trivy trên digest đó, chặn High/Critical đã có bản sửa
                          →  deploy-staging.yml: deploy staging theo digest + smoke qua internet (INF-10)
```

Image (INF-09, M5 plan D-4):

- **Một image, nhiều môi trường.** Image chỉ build sau khi test đã chạy trên đúng cây mã đó trong cùng lần chạy (`needs: verify`). Mọi bước sau dùng **digest** (`…@sha256:…`), không dùng tag. Tag duy nhất là `sha-<commit đầy đủ>`; không có `latest`.
- **PR cũng build image**, chỉ không đẩy: Dockerfile hỏng thì PR đỏ trước khi gộp. Tóm tắt của job `image` ghi digest đã đẩy.
- **Jar build lại trong Docker** (D-1), không chép jar từ job `verify`. Build lại từ đúng cây mã đã test (`needs: verify`) nên độ tin cậy như nhau. Giữ Dockerfile tự đủ thì `docker build` chạy được ở máy dev, ở PR, ở CI như nhau, và không phải chuyển jar giữa các job qua artifact.
- Cache layer Docker ở cache của Actions (`type=gha`, mỗi image một scope). `provenance: false`: mỗi tag một manifest trong GHCR.
- **Trivy** (`aquasecurity/trivy-action`, ghim theo commit vì tag có thể bị dời sang mã khác): `--severity HIGH,CRITICAL --ignore-unfixed`. Lỗi chưa có bản sửa không chặn, vì không làm gì được. Ngoại lệ ghi ở [`.trivyignore`](../.trivyignore), mỗi dòng có lý do và ngày xem lại.
- Hai Dockerfile chạy `apk upgrade` ở stage runtime: base image Temurin, Node ra bản mới chậm hơn Alpine vá lỗi (lần quét đầu, 2026-12-16: 12 lỗi High của openssl, busybox, sqlite trong base backend). Image frontend xóa npm, corepack, yarn: lúc chạy chỉ cần `node`, mà npm đi kèm mang 35 lỗi High (tar, cross-spawn…).
- `concurrency`: PR hủy lần chạy cũ; `main` không hủy giữa chừng, lần sau chờ lần trước.

### 5.1. Từng bước: một thay đổi đi từ máy dev tới image

Từ ngữ của GitHub Actions: **workflow** là một file `.yml` (khi nào chạy, chạy gì); mỗi lần kích hoạt là một **run**; run gồm các **job**, mỗi job chạy trên **một máy ảo Ubuntu mới tinh** (`runs-on: ubuntu-latest`), bước đầu `actions/checkout` kéo đúng commit về, chạy xong máy bị xóa. Job chờ nhau bằng `needs:` (mũi tên trên sơ đồ của run); không có `needs` thì chạy song song.

Vì máy luôn trống, CI chỉ thấy **những gì có trong git**. File bị `.gitignore`, file chưa commit, thư mục trống trên máy dev: CI không có. (Ví dụ thật ở INF-09: `frontend/public/` trống, git không giữ, `docker build` trên máy dev chạy được còn ở CI thì hỏng; Dockerfile giờ tự tạo thư mục đó.)

**Bước 0 — máy dev.** Nhánh từ `main`; `./mvnw spotless:apply`, `./mvnw verify` / `pnpm lint`, `pnpm test`; commit, push nhánh. Hook `.githooks/pre-push` chặn push thẳng vào `main` (§1).

**Bước 1 — mở PR: kiểm tra.** Cả ba workflow chạy cùng lúc (tên check trên PR là `backend-verify`, `frontend-verify`, `backend-image`, `frontend-image`):

| Workflow | Job | Làm gì |
|---|---|---|
| `backend.yml` | `verify` | `./mvnw verify`: format, unit, integration test (Testcontainers dựng PostgreSQL thật), ArchUnit, JaCoCo ≥ 80% |
| | `mutation` (song song) | PIT trên domain, điểm ≥ 80% |
| | `image` (sau `verify`) | `docker build` image backend, **không đẩy** |
| `frontend.yml` | `verify` | install, lint, format, typecheck, vitest, `pnpm build` |
| | `image` | `docker build` image frontend, **không đẩy** |
| `e2e.yml` | `guest-journeys` | PostgreSQL trống + backend jar + frontend bản production, Playwright đi luồng mua hàng trên Chrome thật. PR có thay đổi `frontend/` còn đo Lighthouse trước khi test thay đổi dữ liệu (WEB-18) |

Job `smoke`, `scan` hiện *skipped* ở PR: đúng như thiết kế. Push thêm commit vào PR thì lần chạy cũ bị hủy.

**Bước 2 — gộp.** Mọi check xanh thì `gh pr merge <n> --rebase --delete-branch` (§1).

**Bước 3 — push lên `main`: đóng gói và cất image.** Chỉ workflow của phần bị đổi chạy; `mutation` và E2E không chạy lại (§5.2).

1. `verify` chạy lại trên đúng cây mã đã vào `main`.
2. `image`: build **một lần**, đẩy `ghcr.io/<owner>/strideshop-{backend,frontend}:sha-<commit>`. Tóm tắt của run ghi digest.
3. Song song trên digest đó: `smoke` (máy mới kéo image về chạy: backend với PostgreSQL trống, chờ health `UP`, gọi `/api/v1/products`, kiểm user không phải root; frontend gọi `/robots.txt`) và `scan` (Trivy).
4. Run trên `main` không bị hủy giữa chừng; run sau xếp hàng chờ.

**Bước 4 — deploy staging (INF-10).** Job gọi `deploy-staging.yml`, chi tiết ở [runbook staging §5](runbooks/staging.md#5-job-deploy-staging). Nó đưa đúng digest đã qua `smoke` và `scan` lên VPS, smoke qua internet. Rollback là deploy lại digest trước. Production về sau: cùng digest, có người bấm duyệt.

**Ngoài luồng PR.** Dependabot mỗi thứ Hai mở PR nâng thư viện Maven và action (§1); các PR đó đi đúng bước 1–3.

Chưa xếp vào mốc nào: gitleaks ([08](08-security.md)), CodeQL và quét dependency ngay ở PR (NFR-SEC-02), Lighthouse CI ([07](07-frontend.md), TD-27). Dọn image cũ trên GHCR: đã bật lịch hằng tuần (TD-26).

### 5.2. Tiết kiệm phút Actions

Repo public dùng runner thường miễn phí, không giới hạn phút (REPO-01). Trước đó repo private gói Free chỉ có 2.000 phút mỗi tháng, mỗi job làm tròn lên một phút; từ 2026-12-10 tới 2026-12-17 đã dùng khoảng 1.830 phút (cộng từ thời gian từng job, không phải số của trang Billing). Những gì đã bỏ lúc đó và vẫn giữ, vì CI nhanh hơn:

| Bỏ gì | Phút | Vì sao bỏ được |
|---|---|---|
| `mutation` trên `main` | 278 | Đo chất lượng test, không phải app; PR đã chạy |
| E2E trên `main` | 101 | PR đã chạy; trên `main` có smoke test của staging |

CI của PR chỉ sửa docs (155 phút) cũng từng bỏ, nay chạy lại vì check bắt buộc phải luôn chạy (§1). `verify` vẫn chạy lại trên `main`: image sắp deploy phải được test trên đúng cây mã của nó.

Cái giá: hai PR cùng xanh nhưng hỏng khi gộp chung thì `verify` ở `main` vẫn bắt lỗi ở mức test, còn lỗi chỉ E2E thấy thì không. Nghi ngờ thì rebase PR trước khi gộp, hoặc chạy tay `e2e.yml` trên `main`.

## 6. Chiến lược deploy & rollback

| Kỹ thuật | Áp dụng |
|---|---|
| Rolling / Blue-green | Chưa làm: một instance tới M8. Khi cần, chạy 2 container và để nginx chuyển upstream |
| Migration tương thích ngược | Expand → deploy code → contract (không xóa cột trong cùng release đổi code) |
| Feature flag | Bật tắt Drop, mã giảm giá, OpenSearch (Togglz hoặc bảng `feature_flag` đơn giản) |
| Rollback | Deploy lại **digest** của image trước đó (≤ 5 phút, NFR-OPS-01; diễn tập ở INF-10); migration không rollback, chỉ tiến |
| Graceful shutdown | `server.shutdown=graceful`, readiness probe về `OUT_OF_SERVICE` trước khi tắt |

## 7. Kubernetes & Terraform (M9, tùy chọn)

- Manifests: `Deployment` (2 replica api), `Service`, `Ingress`, `HorizontalPodAutoscaler` (CPU 70%), `ConfigMap`, `Secret`, liveness/readiness probe từ Actuator.
- Chạy thử bằng `kind` hoặc `k3d` trên máy, không cần cloud.
- Terraform: mô tả hạ tầng cloud (DB, bucket, DNS) để tạo lại được từ đầu.
