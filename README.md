# StrideShop

[![backend](https://github.com/hungle123-dev/strideshop/actions/workflows/backend.yml/badge.svg?branch=main)](https://github.com/hungle123-dev/strideshop/actions/workflows/backend.yml)

Website thương mại điện tử bán giày và đồ thể thao — project cá nhân luyện kỹ năng Software Engineer (Java Spring Boot + Next.js). Tính năng lấy cảm hứng từ các website bán lẻ thể thao lớn; không dùng thương hiệu, logo hay hình ảnh của bên nào. Dữ liệu sản phẩm là dữ liệu giả.

> Trạng thái: **`v0.1.0` — xong M0 (nền móng domain)**: domain thuần Java + test, chưa có Spring/DB/UI. Tiếp theo: M1 Catalog (Spring Boot + PostgreSQL). Xem [CHANGELOG](CHANGELOG.md).

## Cấu trúc

```
strideshop/
├── backend/            Java 21, Maven — domain + (từ M1) Spring Boot API
├── frontend/           (M2) Next.js
├── infra/              (M5) Docker, K8s, Terraform
├── load-tests/         (M3+) k6
├── docs/               Tài liệu kỹ thuật: yêu cầu, kiến trúc, ADR…  → bắt đầu ở docs/README.md
└── .github/workflows/  CI
```

## Chạy local

Yêu cầu: JDK 21 trở lên (Maven không cần cài sẵn — dùng wrapper).

Sau khi clone, bật hook chặn push thẳng lên `main` (một lần cho mỗi bản clone):

```bash
git config core.hooksPath .githooks
```

```bash
cd backend
./mvnw verify            # build + unit test + ArchUnit + coverage + kiểm tra format
./mvnw spotless:apply    # tự format code theo Google Java Style
```

Báo cáo coverage: `backend/target/site/jacoco/index.html`.
Mutation testing (chậm hơn, ~1–2 phút): `./mvnw test-compile org.pitest:pitest-maven:mutationCoverage` → `backend/target/pit-reports/index.html`.

## Quy ước

- Nhánh ngắn từ `main`: `feat/DOM-03-stock-item`, `fix/...`; gộp PR bằng rebase (không merge commit, không squash).
- Commit theo [Conventional Commits](https://www.conventionalcommits.org): `feat(inventory): reserve stock (FR-CHK-02)`.
- Không push thẳng lên `main` (hook `.githooks/pre-push` chặn); mọi thay đổi vào `main` qua PR.
- Mỗi PR phải qua CI và thỏa Definition of Done trong [docs/09-testing-strategy.md](docs/09-testing-strategy.md#8-definition-of-done-cho-mỗi-story).

## Tài liệu

Xem [docs/README.md](docs/README.md).
