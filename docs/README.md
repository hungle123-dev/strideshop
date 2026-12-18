# StrideShop — Bộ tài liệu kỹ thuật (SWE Docs)

> **StrideShop** là tên tạm của project: một website thương mại điện tử bán giày và đồ thể thao, **lấy cảm hứng về tính năng và trải nghiệm** từ adidas.com. Đây là project cá nhân để luyện kỹ năng Software Engineer, **không** sao chép thương hiệu, logo, hình ảnh hay nội dung của adidas. Mọi dữ liệu sản phẩm là dữ liệu giả (seed data).

Bộ tài liệu này đi theo đúng thứ tự một kỹ sư làm một sản phẩm thật: **khảo sát → yêu cầu → mô hình nghiệp vụ → kiến trúc → dữ liệu → API → frontend → bảo mật → kiểm thử → triển khai → vận hành → lộ trình**. Mỗi tài liệu chỉ ra bài học nào trong bộ [Lessons](file:///D:/LearningSE/Lessons/README.md) bạn nên đọc trước.

---

## Mục lục

| # | Tài liệu | Trả lời câu hỏi | Bài học liên quan |
|---|---|---|---|
| 00 | [Tầm nhìn và phạm vi](00-vision-scope.md) | Làm **cái gì**, cho **ai**, **vì sao**, và **không** làm gì | G2.01, G2.03, G2.04 |
| 01 | [Khảo sát website tham chiếu](01-requirements-discovery.md) | Lấy requirement từ adidas.com **như thế nào**, quan sát được gì | G2.03 |
| 02 | [SRS — Đặc tả yêu cầu](02-srs.md) | Yêu cầu chức năng / phi chức năng đánh số, user story, acceptance criteria | G2.03, G2.04 |
| 03 | [Mô hình nghiệp vụ (DDD)](03-domain-model.md) | Bounded context, aggregate, bất biến, state machine | G0.03, G3.09 |
| 04 | [Kiến trúc hệ thống](04-architecture.md) | C4, modular monolith, hexagonal, luồng chính, tech stack | G3.06, G3.07, G3.08 |
| 05 | [Thiết kế cơ sở dữ liệu](05-database-design.md) | ERD, bảng, index, transaction, locking, migration, cache | G0.17, G4.04–G4.10 |
| 06 | [Thiết kế API](06-api-design.md) | REST convention, lỗi, phân trang, idempotency, danh mục endpoint | G4.01, G4.02, G4.12 |
| 07 | [Frontend Next.js](07-frontend.md) | Rendering strategy, cấu trúc thư mục, state, SEO, a11y | G0.16 |
| 08 | [Bảo mật](08-security.md) | Xác thực, phân quyền, OWASP, threat model STRIDE | G8.01–G8.06 |
| 09 | [Chiến lược kiểm thử](09-testing-strategy.md) | Test pyramid, TDD, Testcontainers, E2E, load test, DoD | G5.01–G5.06 |
| 10 | [DevOps và triển khai](10-devops.md) | Docker, CI/CD, môi trường, 12-factor, deploy | G1.05, G6.01–G6.06 |
| 11 | [Giám sát và độ tin cậy](11-observability.md) | Log, metric, trace, health, SLO, runbook | G7.01–G7.05 |
| 12 | [Mở rộng: kịch bản "Drop" / Flash sale](12-scaling-flash-sale.md) | Hệ thống chịu tải đột biến ra sao | G9.01–G9.06 |
| 13 | [Lộ trình, backlog và quy trình](13-roadmap-backlog.md) | Mốc M0–M9 và AI-1..AI-3, epic, story, sprint, Definition of Done | G2.02, G2.05, G1.03 |
| 14 | [Cấu trúc source BE & Coding convention](14-backend-structure-conventions.md) | Mỗi folder/file làm gì, đặt tên, quy tắc viết code | G1.08, G3.07, G4.03 |
| 15 | [Template code backend](15-backend-code-templates.md) | File mẫu cho từng loại class | G3.07, G4.03 |
| 16 | [Bản đồ bài học theo mốc](16-lesson-map.md) | Mỗi mốc, mỗi story áp dụng bài học nào, áp vào đâu | Toàn bộ G0–G10 |
| 17 | [Một câu chuyện, toàn bộ hệ thống](17-usecase-walkthrough.md) | Mọi luồng đã làm, kể theo một câu chuyện: code, vì sao làm thế, học được gì | G4.06, G4.07, G4.15 |
| — | [Review — các case sai đã gặp](reviews/) | Lỗi nào đã lọt qua test, vì sao, sửa ra sao; danh sách soát trước PR | G5.01–G5.06, G10.03 |
| — | [Runbook staging](runbooks/staging.md) | Dựng máy chủ, deploy, rollback, backup và khôi phục **từng lệnh** | G6.01–G6.03, G6.06 |
| — | [ADR — Nhật ký quyết định kiến trúc](adr/) | **Vì sao** chọn cách này mà không chọn cách khác | G3.10, G10.03 |

---

## Cách dùng bộ tài liệu

1. **Đọc theo thứ tự 00 → 04** trước khi viết dòng code đầu tiên. Đó là "bức tranh tổng".
2. **05 → 12 là tài liệu tham chiếu**: đọc phần liên quan khi bắt đầu một story. Ví dụ làm story giỏ hàng thì đọc mục Cart ở 02, 03, 05, 06.
3. **Tài liệu là sống** (living docs): sửa qua Pull Request cùng với code. Code khác tài liệu thì một trong hai đang sai, sửa ngay.
4. Mọi yêu cầu có **mã định danh** (`FR-CAT-01`, `NFR-PERF-01`…). Commit, test, PR đều nhắc tới mã này để truy vết được (xem [G2.04 mục ma trận truy vết](file:///D:/LearningSE/Lessons/gd2-quy-trinh/04-prd-srs.md)).
5. Quyết định nào "khó đảo ngược" thì phải có ADR trong [adr/](adr/).

## Ký hiệu dùng chung

| Ký hiệu | Nghĩa |
|---|---|
| **Must / Should / Could / Won't** | Mức ưu tiên MoSCoW |
| `M0`…`M9`, `AI-1`…`AI-3` | Mốc phát triển (xem [13](13-roadmap-backlog.md)) |
| 🟢 / 🟡 / ⚪ | Làm ở MVP / làm ở mốc sau / tùy chọn mở rộng |
| `G4.03` | Mã bài học trong `D:\LearningSE\Lessons` (ví dụ G4.03 = `gd4-backend/03-spring-boot.md`) |

## Tech stack tóm tắt

| Lớp | Công nghệ |
|---|---|
| Frontend | Next.js 16 (App Router, Cache Components), TypeScript, Tailwind CSS 4, shadcn/ui, TanStack Query, React Hook Form + Zod; Vitest |
| Backend | Java 21, Spring Boot 4.x, Spring Web, Spring Data JPA, Spring Security, Bean Validation |
| Dữ liệu | PostgreSQL 16, Flyway, RabbitMQ; (AI-1) pgvector; (M7) Redis |
| Thanh toán | Stripe (test mode), COD |
| Lưu ảnh | Chuẩn S3: SeaweedFS ở local, Cloudflare R2 ở staging |
| Kiểm thử | JUnit 6, AssertJ, Mockito, Testcontainers, Playwright, k6 |
| Hạ tầng | Docker, Docker Compose, nginx, GitHub Actions, (mốc sau) Kubernetes, Terraform |
| Giám sát | SLF4J + Logback JSON, Micrometer (`/actuator/prometheus`), UptimeRobot; (M8) Prometheus, Grafana, OpenTelemetry |
