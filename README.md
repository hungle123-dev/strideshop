# StrideShop

[![backend](https://github.com/hungle123-dev/strideshop/actions/workflows/backend.yml/badge.svg?branch=main)](https://github.com/hungle123-dev/strideshop/actions/workflows/backend.yml)
[![frontend](https://github.com/hungle123-dev/strideshop/actions/workflows/frontend.yml/badge.svg?branch=main)](https://github.com/hungle123-dev/strideshop/actions/workflows/frontend.yml)

Website thương mại điện tử bán giày và đồ thể thao — project cá nhân luyện kỹ năng Software Engineer (Java Spring Boot + Next.js). Tính năng lấy cảm hứng từ các website bán lẻ thể thao lớn; không dùng thương hiệu, logo hay hình ảnh của bên nào. Dữ liệu sản phẩm là dữ liệu giả.

> Trạng thái: **`v0.3.0` — xong M2 (Frontend shop)**: web Next.js với mega menu, PLP lọc/sắp xếp đồng bộ URL, PDP chọn màu và size, mini-cart và trang giỏ; Cart API cho guest. Tiếp theo: M3 checkout và đặt hàng. Xem [CHANGELOG](CHANGELOG.md).

## Cấu trúc

```
strideshop/
├── backend/            Java 21, Maven, Spring Boot 4 — domain + API
├── frontend/           Next.js 16, TypeScript, Tailwind 4, shadcn/ui — web shop
├── infra/              (M5) Docker, K8s, Terraform
├── load-tests/         (M3+) k6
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
docker compose -f infra/docker/docker-compose.yml up -d   # PostgreSQL 16 ở localhost:55432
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

DB đã seed trước `v0.3.0` có URL ảnh cũ (không tồn tại): `docker exec -i strideshop-postgres-1 psql -U app -d strideshop < infra/docker/dev-seed-images.sql`.

Báo cáo coverage: `backend/target/site/jacoco/index.html`.
Mutation testing (chậm hơn, ~1–2 phút): `./mvnw test-compile org.pitest:pitest-maven:mutationCoverage` → `backend/target/pit-reports/index.html`.

## Quy ước

- Nhánh ngắn từ `main`: `feat/DOM-03-stock-item`, `fix/...`; gộp PR bằng rebase (không merge commit, không squash).
- Commit theo [Conventional Commits](https://www.conventionalcommits.org): `feat(inventory): reserve stock (FR-CHK-02)`.
- Không push thẳng lên `main` (hook `.githooks/pre-push` chặn); mọi thay đổi vào `main` qua PR.
- Mỗi PR phải qua CI và thỏa Definition of Done trong [docs/09-testing-strategy.md](docs/09-testing-strategy.md#8-definition-of-done-cho-mỗi-story).

## Tài liệu

Xem [docs/README.md](docs/README.md).
