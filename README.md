# StrideShop

[![backend](https://github.com/hungle123-dev/strideshop/actions/workflows/backend.yml/badge.svg?branch=main)](https://github.com/hungle123-dev/strideshop/actions/workflows/backend.yml)
[![frontend](https://github.com/hungle123-dev/strideshop/actions/workflows/frontend.yml/badge.svg?branch=main)](https://github.com/hungle123-dev/strideshop/actions/workflows/frontend.yml)

Website thương mại điện tử bán giày và đồ thể thao — project cá nhân luyện kỹ năng Software Engineer (Java Spring Boot + Next.js). Tính năng lấy cảm hứng từ các website bán lẻ thể thao lớn; không dùng thương hiệu, logo hay hình ảnh của bên nào. Dữ liệu sản phẩm là dữ liệu giả.

> Trạng thái: **`v0.6.0` — xong M5 (Triển khai và quản trị)**: staging chạy thật trên internet, gộp vào `main` là tự deploy và tự lùi khi hỏng; admin quản lý sản phẩm, ảnh, tồn kho và nhân viên xử lý đơn trên web. Đo k6 trên staging: danh sách p95 142 ms ở 100 RPS, đặt đơn p95 127 ms ở 20 RPS ([số đo](docs/perf/staging-k6.md)). Tiếp theo: M6 sự kiện và tìm kiếm. Xem [CHANGELOG](CHANGELOG.md).

## Cấu trúc

```
strideshop/
├── backend/            Java 21, Maven, Spring Boot 4 — domain + API
├── frontend/           Next.js 16, TypeScript, Tailwind 4, shadcn/ui — web shop
├── e2e/                Playwright — test cả hệ thống qua trình duyệt
├── infra/              Docker Compose cho máy dev và staging
├── load-tests/         k6
├── docs/               Tài liệu kỹ thuật: yêu cầu, kiến trúc, ADR…  → bắt đầu ở docs/README.md
└── .github/workflows/  CI
```

## Chạy local

Yêu cầu: JDK 21 trở lên (Maven không cần cài sẵn — dùng wrapper) và Docker (PostgreSQL local, integration test bằng Testcontainers).

Sau khi clone, bật hook chặn push thẳng lên `main` (một lần cho mỗi bản clone):

```bash
git config core.hooksPath .githooks
```

```bash
docker compose -f infra/docker/docker-compose.yml up -d   # PostgreSQL 16 ở localhost:55432, Mailpit (email) ở http://localhost:8025, SeaweedFS (kho ảnh) ở :8333, RabbitMQ ở :5672 (xem queue: http://localhost:15672, app/app)
cd backend
./mvnw verify            # build + unit test + integration test (Docker) + ArchUnit + coverage + format
./mvnw spotless:apply    # tự format code (google-java-format kiểu AOSP, docs/14 §5.1)
./mvnw spring-boot:run -Dspring-boot.run.profiles=local   # chạy API ở http://localhost:8080, Flyway tự migrate
./mvnw spring-boot:run -Dspring-boot.run.profiles=local,seed   # lần đầu: thêm 1.500 sản phẩm giả (DB trống mới chạy)
# Swagger UI: http://localhost:8080/swagger-ui.html (chỉ profile local); OpenAPI JSON: /v3/api-docs
```

Cổng PostgreSQL mặc định là `55432` để không trùng PostgreSQL cài sẵn trên máy; đổi bằng biến `POSTGRES_PORT` (dùng cho cả compose lẫn profile `local`).

Kiểm tra nhanh: `curl localhost:8080/actuator/health` → `{"status":"UP",…}`.

### Frontend

Yêu cầu: Node 22 và pnpm 10 (`corepack enable`). Backend chạy ở `:8080` như trên.

```bash
cd frontend
pnpm install         # cài và sinh types API từ openapi.json (pnpm gen:api)
pnpm dev             # http://localhost:3000, /api/v1/* chuyển tiếp tới backend
pnpm lint && pnpm format:check && pnpm typecheck && pnpm test && pnpm build   # những gì CI frontend chạy
```

Đổi API backend thì chạy lại `OpenApiExportIT` (hoặc `./mvnw verify`): test ghi `frontend/openapi.json` mới và đỏ một lần để nhắc commit file đó.

DB đã seed trước `v0.5.0` có URL ảnh cũ (ghi cứng `localhost:3000`, web chạy cổng khác thì ảnh hỏng): `docker exec -i strideshop-postgres-1 psql -U app -d strideshop < infra/docker/dev-seed-images.sql`.

### Test E2E

Trình duyệt thật đi hết luồng mua hàng. Cần Docker, JDK 21, Node 22 và `pnpm install` đã chạy ở `frontend/`. Playwright tự dựng database trống, backend và frontend ở cổng riêng (55440, 8180, 3100), không đụng server và dữ liệu dev.

```bash
cd e2e
pnpm install
pnpm exec playwright install chromium   # một lần; hoặc đặt E2E_CHANNEL=msedge để dùng Edge có sẵn
pnpm test                               # khoảng 2 phút, phần lớn là build
pnpm report                             # xem ảnh và trace khi có test đỏ
pnpm db:stop                            # tắt database của E2E
```

### Trả bằng thẻ (tùy chọn)

Không có key Stripe thì COD vẫn chạy, backend dùng cổng thanh toán giả. Muốn thử thẻ, cần tài khoản Stripe ở **test mode** và [Stripe CLI](https://docs.stripe.com/stripe-cli):

1. Chép `backend/.env.example` thành `backend/.env`, `frontend/.env.example` thành `frontend/.env.local` rồi điền key test (`sk_test_…`, `pk_test_…`).
2. Chạy `stripe listen --forward-to localhost:8080/api/v1/webhooks/stripe`, chép secret `whsec_…` nó in ra vào `backend/.env`, khởi động lại backend và frontend.
3. Thử thẻ `4242 4242 4242 4242` (thành công), `4000 0000 0000 0002` (bị từ chối), `4000 0025 0000 3155` (cần 3-D Secure).

Báo cáo coverage: `backend/target/site/jacoco/index.html`.
Mutation testing (chậm hơn, ~1–2 phút): `./mvnw test-compile org.pitest:pitest-maven:mutationCoverage` → `backend/target/pit-reports/index.html`.

## Quy ước

- Nhánh ngắn từ `main`: `feat/DOM-03-stock-item`, `fix/...`; gộp PR bằng rebase (không merge commit, không squash).
- Commit theo [Conventional Commits](https://www.conventionalcommits.org): `feat(inventory): reserve stock (FR-CHK-02)`.
- Không push thẳng lên `main` (hook `.githooks/pre-push` chặn); mọi thay đổi vào `main` qua PR.
- Mỗi PR phải qua CI và thỏa Definition of Done trong [docs/09-testing-strategy.md](docs/09-testing-strategy.md#8-definition-of-done-cho-mỗi-story).

## Tài liệu

Xem [docs/README.md](docs/README.md).
