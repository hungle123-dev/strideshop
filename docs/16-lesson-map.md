# 16 — Bản đồ bài học theo mốc

| | |
|---|---|
| **Nguồn** | Bộ bài [Lessons](file:///D:/LearningSE/Lessons/README.md) (G0–G10, ví dụ trong bài viết quanh project TicketHub) |
| **Dùng cho** | Sắp làm mốc hay story nào thì đọc bài của nó; review thiết kế thì đối chiếu với bài |
| **Thay cho** | Cột "Bài học trọng tâm" ở [13 §2](13-roadmap-backlog.md#2-các-mốc-milestones), cột đó chỉ nêu tên bài, không nói áp vào đâu |

Mỗi dòng ghi bài **áp vào chỗ nào trong StrideShop**. Ký hiệu: ✅ mốc đã xong (đọc lại để đối chiếu), 🚧 đang làm, ⏳ sắp tới. Code đi ngược bài thì ghi ở cột áp dụng và đưa vào nợ kỹ thuật hoặc kế hoạch mốc.

## 1. Dùng ở mọi mốc

| Bài | Áp vào |
|---|---|
| [G1.01](file:///D:/LearningSE/Lessons/gd1-cong-cu/01-git-co-ban.md)–[G1.03](file:///D:/LearningSE/Lessons/gd1-cong-cu/03-branching-commit.md) Git, Conventional Commits, SemVer | Nhánh `feat/…`, commit kèm mã story, gộp PR bằng rebase, tag mỗi mốc |
| [G1.08](file:///D:/LearningSE/Lessons/gd1-cong-cu/08-clean-code.md) Clean code, [G1.09](file:///D:/LearningSE/Lessons/gd1-cong-cu/09-refactoring.md) Refactoring, [G1.10](file:///D:/LearningSE/Lessons/gd1-cong-cu/10-code-review.md) Code review | Đọc lại PR trước khi merge; dọn code nhỏ khi đụng tới file |
| [G2.02](file:///D:/LearningSE/Lessons/gd2-quy-trinh/02-scrum-kanban.md) Scrum/Kanban, [G2.05](file:///D:/LearningSE/Lessons/gd2-quy-trinh/05-uoc-luong.md) Ước lượng | Kế hoạch sprint, SP, velocity, retro trong `sprints/m<N>-plan.md` |
| [G3.10](file:///D:/LearningSE/Lessons/gd3-thiet-ke/10-adr-design-doc.md) ADR | Mỗi quyết định khó đảo ngược có một file trong [adr/](adr/) |
| [G5.01](file:///D:/LearningSE/Lessons/gd5-kiem-thu/01-unit-test.md) Unit test, [G5.05](file:///D:/LearningSE/Lessons/gd5-kiem-thu/05-chat-luong-code.md) Coverage, mutation | Ngưỡng JaCoCo ≥ 80%, PIT domain ≥ 80% |
| [G10.01](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/01-viet-tai-lieu.md) Viết tài liệu | Docs sửa cùng PR với code (docs/README "tài liệu là sống") |
| [G10.03](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/03-trade-off-tech-debt.md) Trade-off, nợ kỹ thuật | Bảng nợ kỹ thuật [13 §5](13-roadmap-backlog.md#5-nợ-kỹ-thuật-tech-debt-register) |
| [G10.04](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/04-ai-coding-tools.md) AI coding có kiểm soát | Phần cốt lõi chủ dự án tự viết, hoặc AI viết và giải thích từng dòng ([13 §6](13-roadmap-backlog.md#6-dùng-ai-coding-tools-có-kiểm-soát)) |

## 2. ✅ M0 — Domain thuần Java

| Bài | Áp vào |
|---|---|
| [G0.01](file:///D:/LearningSE/Lessons/gd0-nen-tang/01-java-hien-dai.md) Java hiện đại, [G0.02](file:///D:/LearningSE/Lessons/gd0-nen-tang/02-oop.md) OOP | Record, enum, switch theo kiểu ở `GlobalExceptionHandler` |
| [G0.03](file:///D:/LearningSE/Lessons/gd0-nen-tang/03-value-object-entity.md) Value object, entity | VO: `Money`, `Email`, `ShippingAddress`; entity/aggregate: `Order`, `Product`, `StockItem` |
| [G3.01](file:///D:/LearningSE/Lessons/gd3-thiet-ke/01-nguyen-ly.md) SOLID, [G3.05](file:///D:/LearningSE/Lessons/gd3-thiet-ke/05-pattern-behavioral.md) Strategy, State | `PricingRule` (Strategy, thêm rule không sửa code cũ); `OrderStatus.canTransitionTo` (State) |
| [G3.09](file:///D:/LearningSE/Lessons/gd3-thiet-ke/09-ddd.md) DDD | Bounded context, aggregate, domain event ([03](03-domain-model.md)) |
| [G5.02](file:///D:/LearningSE/Lessons/gd5-kiem-thu/02-tdd.md) TDD | Domain M0 viết test trước |

## 3. ✅ M1 — Catalog và PLP (backend)

| Bài | Áp vào |
|---|---|
| [G2.03](file:///D:/LearningSE/Lessons/gd2-quy-trinh/03-yeu-cau.md) Yêu cầu, [G2.04](file:///D:/LearningSE/Lessons/gd2-quy-trinh/04-prd-srs.md) SRS | [02](02-srs.md): FR viết theo EARS, acceptance criteria Gherkin, ma trận truy vết |
| [G3.06](file:///D:/LearningSE/Lessons/gd3-thiet-ke/06-uml-c4-erd.md) UML, C4, ERD; [G3.07](file:///D:/LearningSE/Lessons/gd3-thiet-ke/07-kien-truc-phan-tang.md) Hexagonal | [04](04-architecture.md), ERD ở [05](05-database-design.md), khuôn module ([ADR-0007](adr/0007-lean-hexagonal-style.md)) |
| [G4.01](file:///D:/LearningSE/Lessons/gd4-backend/01-rest-api.md) REST, [G4.02](file:///D:/LearningSE/Lessons/gd4-backend/02-openapi-grpc-graphql.md) OpenAPI | `/api/v1`, problem+json, `frontend/openapi.json` do `OpenApiExportIT` sinh |
| [G4.03](file:///D:/LearningSE/Lessons/gd4-backend/03-spring-boot.md) Spring Boot, [G4.08](file:///D:/LearningSE/Lessons/gd4-backend/08-migration.md) Migration | Flyway V1–V3, Hibernate chỉ `validate`, không sửa migration đã merge |
| [G4.04](file:///D:/LearningSE/Lessons/gd4-backend/04-sql.md) SQL nâng cao, [G4.05](file:///D:/LearningSE/Lessons/gd4-backend/05-index.md) Index + EXPLAIN | PLP bằng SQL viết tay ([ADR-0008](adr/0008-search-read-model.md)), số đo ở [perf/plp-query.md](perf/plp-query.md) |
| [G4.07](file:///D:/LearningSE/Lessons/gd4-backend/07-locking-db.md) Locking (optimistic, UPDATE có điều kiện) | INV-01: giữ hàng bằng một câu UPDATE ([ADR-0005](adr/0005-inventory-reservation.md)) |
| [G5.03](file:///D:/LearningSE/Lessons/gd5-kiem-thu/03-integration-test.md) Testcontainers | `@IntegrationTest`, một container dùng chung |
| [G0.08](file:///D:/LearningSE/Lessons/gd0-nen-tang/08-cay-bst.md) Cây | Cây danh mục `GET /categories/tree` |

## 4. ✅ M2 — Frontend shop

| Bài | Áp vào |
|---|---|
| [G0.16](file:///D:/LearningSE/Lessons/gd0-nen-tang/16-mang-may-tinh.md) Mạng (HTTP, cookie, SameSite) | Cookie `cart_id` HttpOnly, gọi API cùng domain qua rewrite ([07](07-frontend.md)) |
| [G4.10](file:///D:/LearningSE/Lessons/gd4-backend/10-caching-redis.md) Caching (ý tưởng cache, chưa dùng Redis) | `'use cache'` + `cacheLife` ở PLP và Home |
| [G4.07](file:///D:/LearningSE/Lessons/gd4-backend/07-locking-db.md) Optimistic lock | Cột `version` của giỏ; TD-08 đổi lỗi xung đột thành 409 |

## 5. 🚧 M3 — Checkout và đơn hàng

| Story | Bài | Áp vào |
|---|---|---|
| ORD-01 | [G0.17](file:///D:/LearningSE/Lessons/gd0-nen-tang/17-ly-thuyet-csdl.md) Lý thuyết CSDL (ACID, ràng buộc), [G4.08](file:///D:/LearningSE/Lessons/gd4-backend/08-migration.md) | CHECK `total = subtotal − discount + shipping_fee`, sequence mã đơn, index một phần cho job hết hạn |
| ORD-03 | [G0.15](file:///D:/LearningSE/Lessons/gd0-nen-tang/15-concurrency.md) Concurrency, [G4.06](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md) Transaction, [G4.07](file:///D:/LearningSE/Lessons/gd4-backend/07-locking-db.md) Locking | Giữ hàng all-or-nothing trong một transaction; khóa SKU theo thứ tự để không deadlock; `CheckoutConcurrencyIT` |
| ORD-04 | [G4.12](file:///D:/LearningSE/Lessons/gd4-backend/12-idempotency-retry.md) Idempotency, retry, timeout | Giành khóa bằng `INSERT … ON CONFLICT`, lưu và phát lại response; 5xx thì nhả khóa |
| ORD-05 | [G4.06](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md) (không gọi dịch vụ ngoài trong transaction), [G4.12](file:///D:/LearningSE/Lessons/gd4-backend/12-idempotency-retry.md) (timeout) | ORD-05 lúc đầu ngược bài (Stripe trong transaction đặt đơn, giữ khóa tồn kho lúc chờ mạng); **REV-01 đã sửa**: đặt đơn chỉ ghi DB, `POST /checkout/orders/{n}/payment` gọi Stripe sau commit, lỗi → 503 |
| ORD-06 | [G4.02](file:///D:/LearningSE/Lessons/gd4-backend/02-openapi-grpc-graphql.md) Webhook, [G4.12](file:///D:/LearningSE/Lessons/gd4-backend/12-idempotency-retry.md) (nhận trùng), [G3.05](file:///D:/LearningSE/Lessons/gd3-thiet-ke/05-pattern-behavioral.md) Observer, [G9.05](file:///D:/LearningSE/Lessons/gd9-system-design/05-pattern-phan-tan.md) (event sau commit; outbox ở EVT-01) | Xác thực `Stripe-Signature`, dedupe theo `event_id`, listener chạy sau commit đặt trong `ordering` để không có vòng cart ⇄ ordering |
| ORD-07 | [G4.11](file:///D:/LearningSE/Lessons/gd4-backend/11-message-queue.md) Background job, [G4.07](file:///D:/LearningSE/Lessons/gd4-backend/07-locking-db.md) `FOR UPDATE SKIP LOCKED` | ShedLock, job hết hạn chỉ nhả hàng khi tiền không thể về (BD-10, [ADR-0010](adr/0010-late-payment.md)). Deep review bắt 4 chỗ ngược bài: kiểm-rồi-ghi qua hai transaction (G4.06, BD-09), nối hai lượt khóa thành sai thứ tự (G4.07), lô job bị lấp bởi phần tử hỏng (G4.11), khóa idempotency từ snapshot cũ (G4.12); **REV-02 đã sửa**, ghi ở [reviews/](reviews/2026-12-12-ord07-arch01.md) |
| DISC-02 | [G2.03](file:///D:/LearningSE/Lessons/gd2-quy-trinh/03-yeu-cau.md) Yêu cầu, [G10.02](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/02-giao-tiep.md) Đàm phán phạm vi | Luật BD-09..17, dời CART-03 sang M4 ([m3-plan §2.1](sprints/m3-plan.md#21-disc-02--nghiệp-vụ-checkout-và-thanh-toán)) |
| Ranh giới module | [G3.08](file:///D:/LearningSE/Lessons/gd3-thiet-ke/08-monolith-microservices.md) Modular monolith, [G3.01](file:///D:/LearningSE/Lessons/gd3-thiet-ke/01-nguyen-ly.md) Coupling | Không vòng phụ thuộc giữa module (NFR-MAINT-01); luật ArchUnit chặn vòng |
| WEB-10, WEB-11 | [G0.16](file:///D:/LearningSE/Lessons/gd0-nen-tang/16-mang-may-tinh.md) (HTTPS, SameSite), [G8.04](file:///D:/LearningSE/Lessons/gd8-bao-mat/04-ma-hoa-secret.md) Quản lý secret | Cookie `order_access`; key Stripe chỉ qua env |

## 6. ⏳ Các mốc sau

| Mốc | Bài | Áp vào |
|---|---|---|
| M4 Tài khoản và chất lượng | [G8.02](file:///D:/LearningSE/Lessons/gd8-bao-mat/02-authentication.md) Session, JWT, OAuth; [G8.03](file:///D:/LearningSE/Lessons/gd8-bao-mat/03-authorization.md) RBAC; [G8.04](file:///D:/LearningSE/Lessons/gd8-bao-mat/04-ma-hoa-secret.md) Hash mật khẩu; [G5.03](file:///D:/LearningSE/Lessons/gd5-kiem-thu/03-integration-test.md); [G5.04](file:///D:/LearningSE/Lessons/gd5-kiem-thu/04-e2e-contract-load.md) E2E; [G5.06](file:///D:/LearningSE/Lessons/gd5-kiem-thu/06-test-plan.md) Definition of Done | Đăng nhập ([ADR-0003](adr/0003-auth-jwt-refresh-cookie.md)), vai trò member/staff, BCrypt, Playwright E2E-01..05, hủy đơn FR-ORD-06/09 |
| M5 Triển khai | [G6.01](file:///D:/LearningSE/Lessons/gd6-devops/01-docker.md) Docker, [G6.02](file:///D:/LearningSE/Lessons/gd6-devops/02-ci-cd.md) CI/CD, [G6.03](file:///D:/LearningSE/Lessons/gd6-devops/03-moi-truong-12factor.md) 12-Factor, [G6.04](file:///D:/LearningSE/Lessons/gd6-devops/04-cloud.md) Cloud, [G6.06](file:///D:/LearningSE/Lessons/gd6-devops/06-chien-luoc-deploy.md) Deploy, rollback; [G7.03](file:///D:/LearningSE/Lessons/gd7-giam-sat/03-health-alerting.md) Health check; [G5.04](file:///D:/LearningSE/Lessons/gd5-kiem-thu/04-e2e-contract-load.md) Load test | Staging, admin CRUD, k6 cho NFR-PERF-01/02 |
| M6 Sự kiện và tìm kiếm | [G9.05](file:///D:/LearningSE/Lessons/gd9-system-design/05-pattern-phan-tan.md) Outbox; [G4.11](file:///D:/LearningSE/Lessons/gd4-backend/11-message-queue.md) Message queue; [G4.09](file:///D:/LearningSE/Lessons/gd4-backend/09-nosql.md) NoSQL; [G3.08](file:///D:/LearningSE/Lessons/gd3-thiet-ke/08-monolith-microservices.md) Event-driven; [G0.10](file:///D:/LearningSE/Lessons/gd0-nen-tang/10-trie.md) Trie | Đã có: outbox tự viết, ít nhất một lần, bên nhận tự chặn trùng (EVT-01, [ADR-0014](adr/0014-transactional-outbox.md)); RabbitMQ với publisher confirm, ack, queue chờ và queue lỗi (EVT-02, [ADR-0015](adr/0015-rabbitmq-after-outbox.md)). Còn lại: trả TD-01, email bất đồng bộ, facet trên PostgreSQL (OpenSearch chỉ khi đo không đạt), gợi ý tìm kiếm (FR-SRCH-07); ở M6b: đếm lượt mã giảm giá bằng UPDATE có điều kiện (FR-PROMO-03) |
| M7 Bảo mật | [G8.01](file:///D:/LearningSE/Lessons/gd8-bao-mat/01-owasp.md) OWASP, [G8.05](file:///D:/LearningSE/Lessons/gd8-bao-mat/05-bao-mat-api-supply-chain.md) SAST và dependency scan, [G8.06](file:///D:/LearningSE/Lessons/gd8-bao-mat/06-threat-modeling.md) STRIDE; [G9.04](file:///D:/LearningSE/Lessons/gd9-system-design/04-rate-limiting-resilience.md) Rate limiting | Khóa tài khoản (FR-ACC-03), OAuth Google, audit log, threat model, NFR-SEC-04 |
| M8 Quy mô và độ tin cậy | [G7.01](file:///D:/LearningSE/Lessons/gd7-giam-sat/01-logging.md)–[G7.05](file:///D:/LearningSE/Lessons/gd7-giam-sat/05-su-co-postmortem.md) Log, metrics, tracing, SLO, postmortem; [G9.01](file:///D:/LearningSE/Lessons/gd9-system-design/01-scale.md) Scale ngang; [G9.03](file:///D:/LearningSE/Lessons/gd9-system-design/03-cap-consistency.md) Nhất quán; [G9.04](file:///D:/LearningSE/Lessons/gd9-system-design/04-rate-limiting-resilience.md) Resilience; [G9.06](file:///D:/LearningSE/Lessons/gd9-system-design/06-uoc-luong-luyen-de.md); [G0.06](file:///D:/LearningSE/Lessons/gd0-nen-tang/06-stack-queue.md) Queue | Drop và waiting room FIFO (FR-DROP-03), báo cáo "500 người tranh 10 đôi", runbook RB-01 |
| M9 Nâng cao | [G6.05](file:///D:/LearningSE/Lessons/gd6-devops/05-kubernetes-terraform.md) Kubernetes, Terraform; [G3.08](file:///D:/LearningSE/Lessons/gd3-thiet-ke/08-monolith-microservices.md) Tách service; [G9.02](file:///D:/LearningSE/Lessons/gd9-system-design/02-replication-sharding.md) Replication, sharding | Tách search/notification, IaC |

## 7. Bài không gắn chặt với một mốc

| Bài | Ghi chú |
|---|---|
| [G0.04](file:///D:/LearningSE/Lessons/gd0-nen-tang/04-big-o.md)–[G0.13](file:///D:/LearningSE/Lessons/gd0-nen-tang/13-ky-thuat-giai-thuat.md) Big-O, cấu trúc dữ liệu, thuật toán | Bài viết quanh bài toán ghế của TicketHub; StrideShop dùng ít, chủ yếu để luyện phỏng vấn. Chỗ có dùng: [G0.07](file:///D:/LearningSE/Lessons/gd0-nen-tang/07-hash-map-set.md) hash map (gộp dòng trùng SKU khi giữ hàng), [G0.12](file:///D:/LearningSE/Lessons/gd0-nen-tang/12-sap-xep-tim-kiem.md) sắp xếp (thứ tự khóa SKU), [G0.09](file:///D:/LearningSE/Lessons/gd0-nen-tang/09-heap.md) heap (top sellers), [G0.10](file:///D:/LearningSE/Lessons/gd0-nen-tang/10-trie.md) trie (M6) |
| [G1.04](file:///D:/LearningSE/Lessons/gd1-cong-cu/04-maven.md)–[G1.07](file:///D:/LearningSE/Lessons/gd1-cong-cu/07-ide-debugger.md), [G1.11](file:///D:/LearningSE/Lessons/gd1-cong-cu/11-doc-codebase.md) Maven, CI, CLI, debugger, đọc codebase | Công cụ hằng ngày, đọc khi cần |
| [G3.02](file:///D:/LearningSE/Lessons/gd3-thiet-ke/02-dependency-injection.md)–[G3.04](file:///D:/LearningSE/Lessons/gd3-thiet-ke/04-pattern-structural.md) DI, Factory/Builder, Adapter/Proxy | Đã có trong code: `@Builder rehydrate`, các adapter, `PaymentConfiguration` chọn cổng thật hay giả |
| [G10.05](file:///D:/LearningSE/Lessons/gd10-ky-nang-mem/05-mentoring-open-source.md) Mentoring, open source | Tùy chọn |
