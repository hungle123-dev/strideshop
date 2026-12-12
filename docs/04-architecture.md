# 04 — Kiến trúc hệ thống

| | |
|---|---|
| **Đọc trước** | [G3.06 UML/C4/ERD](file:///D:/LearningSE/Lessons/gd3-thiet-ke/06-uml-c4-erd.md), [G3.07 Kiến trúc phân tầng/Hexagonal](file:///D:/LearningSE/Lessons/gd3-thiet-ke/07-kien-truc-phan-tang.md), [G3.08 Monolith vs Microservices](file:///D:/LearningSE/Lessons/gd3-thiet-ke/08-monolith-microservices.md), [G4.03 Spring Boot](file:///D:/LearningSE/Lessons/gd4-backend/03-spring-boot.md) |
| **ADR liên quan** | [0001 Modular monolith](adr/0001-modular-monolith.md), [0002 PostgreSQL](adr/0002-postgresql.md), [0003 JWT + refresh cookie](adr/0003-auth-jwt-refresh-cookie.md), [0004 Rendering Next.js](adr/0004-nextjs-rendering.md), [0005 Reserve tồn kho](adr/0005-inventory-reservation.md) |

## 1. Các động lực kiến trúc (Architecture drivers)

| Driver | Từ yêu cầu | Ảnh hưởng tới kiến trúc |
|---|---|---|
| Một người phát triển, thời gian hạn chế | Vision §6 | Modular monolith, 1 repo, 1 DB |
| Không oversell | NFR-CONS-01 | Transaction + lock ở DB, reservation |
| SEO + tốc độ tải | NFR-SEO-01, NFR-PERF-03 | Next.js SSR/ISR, CDN cho ảnh |
| Đọc nhiều hơn ghi rất nhiều (≈ 100:1) | Bản chất e-commerce | Cache (Redis, ISR), read model cho search |
| Tải đột biến lúc Drop | FR-DROP, NFR-SCAL-02 | Stateless backend, rate limit, hàng đợi |
| Mục tiêu học | G-L1 | Rõ ranh giới module để có thể tách service ở M9 |

## 2. C4 — Level 1: System Context

```mermaid
flowchart TB
  customer["Khách hàng<br/>(Guest / Member)"]
  admin["Admin / Staff"]
  ss["StrideShop<br/>Website TMĐT"]
  stripe["Stripe<br/>(Payment, test mode)"]
  mail["Email Service<br/>(Mailpit local / Resend, SES)"]
  google["Google OAuth<br/>(mốc sau)"]
  customer -->|Duyệt, mua hàng - HTTPS| ss
  admin -->|Quản lý catalog, đơn| ss
  ss -->|Tạo PaymentIntent, refund| stripe
  stripe -->|Webhook| ss
  ss -->|Gửi email| mail
  ss -->|OIDC| google
```

## 3. C4 — Level 2: Container

```mermaid
flowchart LR
  user((Browser))
  subgraph Edge
    cdn[CDN / Reverse proxy<br/>Nginx hoặc Vercel Edge]
  end
  subgraph Frontend
    web[Next.js App<br/>SSR / ISR / RSC<br/>Node 20]
  end
  subgraph Backend
    api[StrideShop API<br/>Spring Boot 4, Java 21<br/>Modular Monolith]
    worker[Background jobs<br/>cùng codebase, profile 'worker'<br/>mốc M6]
  end
  subgraph Data
    pg[(PostgreSQL 16)]
    redis[(Redis 7<br/>cache, rate limit, session phụ)]
    s3[(Object storage<br/>MinIO / S3)]
    search[(OpenSearch<br/>mốc M6)]
    mq[[RabbitMQ / Kafka<br/>mốc M6]]
  end
  user --> cdn --> web
  cdn -->|/api/*| api
  web -->|REST, server-side fetch| api
  api --> pg
  api --> redis
  api --> s3
  api --> search
  api --> mq --> worker
  worker --> pg
  worker --> search
  cdn -->|ảnh| s3
```

| Container | Công nghệ | Vì sao |
|---|---|---|
| **Next.js App** | Next 15 App Router, TS | SSR/ISR cho SEO; React Server Components giảm JS gửi về client |
| **API** | Spring Boot 4 ([ADR-0006](adr/0006-spring-boot-4.md)), Java 21 (virtual threads) | Mục tiêu học; hệ sinh thái mạnh (JPA, Security, Actuator) |
| **PostgreSQL** | 16 | ACID, row lock, JSONB cho thuộc tính động, full-text cơ bản |
| **Redis** | 7 | Cache catalog, rate limit (token bucket), hàng đợi ảo Drop |
| **Object storage** | MinIO / S3 | Ảnh sản phẩm, upload qua presigned URL |
| **OpenSearch** (M6) | — | Faceted search, fuzzy, autocomplete |
| **Message broker** (M6) | RabbitMQ (đơn giản) hoặc Kafka (học sâu) | Event bất đồng bộ, outbox relay |

**Tiến hóa theo mốc**: M1–M5 chỉ cần `web + api + postgres + redis + minio`. Không thêm OpenSearch/MQ trước khi có nhu cầu đo được (YAGNI).

## 4. C4 — Level 3: Component (bên trong API)

### 4.1. Cấu trúc module (modular monolith)

```
backend/
└── src/main/java/com/strideshop/
    ├── StrideShopApplication.java
    ├── common/                      ← dùng chung: Money, Email, AggregateRoot, DomainException, web (lỗi, phân trang, idempotency, cookie)
    ├── catalog/                     ✅ M1
    │   ├── domain/                  ← model/ (Product, Colorway, Sku), exception/, event/ — KHÔNG phụ thuộc Spring
    │   ├── application/             ← dto/, port/driving (…UseCase), port/driven (…RepositoryPort), service/
    │   └── infrastructure/          ← persistence/ (JPA entity, repository), adapter/, restapi/ (controller)
    ├── inventory/   (cùng cấu trúc) ✅ M1
    ├── search/                      ✅ M1 read model SQL (ADR-0008); M6: adapter OpenSearch
    ├── cart/                        ✅ M2
    ├── pricing/                     ✅ M0 (domain), dùng ở checkout M3
    ├── ordering/                    ✅ M3 — gồm cả thanh toán: Payment, PaymentGatewayPort, Stripe adapter, webhook
    ├── devseed/                     ← công cụ sinh dữ liệu dev, không phải module nghiệp vụ
    ├── customer/                    ⏳ M4
    ├── notification/                ⏳ M6 (M3: OrderNotificationPort ghi log trong ordering)
    ├── review/, wishlist/           ⏳ M6
    └── admin/                       ⏳ M5 — BFF cho trang admin (gọi các module qua application/)
```

Không có module `payment` riêng: tiền gắn chặt với vòng đời đơn (một đơn thẻ một `Payment`, BD-16), tách ra chỉ thêm một ranh giới phải đồng bộ. Cổng thanh toán là dịch vụ ngoài sau port `PaymentGatewayPort`.

### 4.2. Hexagonal trong mỗi module

```
            ┌──────────────── module "ordering" ───────────────────────────────┐
  HTTP ───► │ infrastructure/restapi (CheckoutController)                       │
            │     │                                                             │
            │     ▼                                                             │
            │ application/service (PlaceOrderService, StartCardPaymentService)  │
            │     │  ──► inventory.application.port.driving.ReserveStockUseCase (gọi thẳng use case của module kia)
            │     │  ──► cart.application.port.driving.ClearCartUseCase
            │     │  ──► port/driven: OrderRepositoryPort ──► infrastructure/adapter (JPA)
            │     │  ──► port/driven: PaymentGatewayPort  ──► infrastructure/adapter (Stripe / giả)
            │     ▼                                                             │
            │ domain (Order, Payment, OrderStatus, rules)                       │
            └───────────────────────────────────────────────────────────────────┘
```

Gọi module khác **không** qua port driven + adapter riêng: dùng thẳng interface `…UseCase` ở `application/port/driving` của module đó (khuôn A1A, [ADR-0007](adr/0007-a1a-code-style.md)). Port driven chỉ dành cho thứ nằm ngoài ứng dụng (DB, Stripe, mail).

**Luật phụ thuộc** (kiểm tra tự động bằng ArchUnit hoặc Spring Modulith):
- `domain` không import `org.springframework.*`, `jakarta.persistence.*`.
- `infrastructure` (controller, adapter) → `application` (service, port) → `domain`.
- Module A chỉ gọi `B.application` (use case, port), không được import `B.domain`, `B.infrastructure` (ArchUnit, [14 §7](14-backend-structure-conventions.md#7-công-cụ-kiểm-tra-tự-động); khuôn theo [ADR-0007](adr/0007-a1a-code-style.md)).
- Tránh chu trình phụ thuộc giữa module; module cần phản ứng với module khác thì nghe domain event của nó.

Trích `backend/src/test/java/com/strideshop/ArchitectureTest.java` (bản đầy đủ có thêm luật theo tầng và theo hậu tố tên class):

```java
@Test
void applications_use_other_modules_only_through_their_application() {
  for (String module : MODULES) {
    noClasses().that().resideInAPackage(BASE + module + ".application..")
        .should().dependOnClassesThat()
        .resideInAnyPackage(otherModules(module, ".domain", ".infrastructure"))
        .check(CLASSES);
  }
}

@Test
void modules_have_no_dependency_cycles() {
  slices().matching(BASE + "(*)..").should().beFreeOfCycles().check(CLASSES);
}

@Test
void common_does_not_depend_on_modules() {
  noClasses().that().resideInAPackage(BASE + "common..")
      .should().dependOnClassesThat().resideInAnyPackage(/* mọi module + devseed */)
      .check(CLASSES);
}
```

> **Gợi ý**: [Spring Modulith](https://spring.io/projects/spring-modulith) cung cấp sẵn kiểm tra ranh giới module, publish event giữa module có lưu bảng (event publication registry ≈ outbox), và sinh tài liệu C4. Rất hợp với project này.

### 4.3. Cấu trúc monorepo

```
strideshop/
├── backend/            Spring Boot (Maven)
├── frontend/           Next.js (pnpm)
├── infra/
│   ├── docker/         docker-compose.yml, Dockerfile
│   ├── k8s/            (M9)
│   └── terraform/      (M9)
├── load-tests/         k6 scripts
├── docs/               ← bộ tài liệu này
└── .github/workflows/  CI/CD
```

## 5. Các luồng chính (Sequence)

### 5.1. Xem PLP (đọc nhiều — tối ưu cache)

```mermaid
sequenceDiagram
  participant B as Browser
  participant N as Next.js (server)
  participant A as API
  participant R as Redis
  participant P as PostgreSQL
  B->>N: GET /men-shoes?size=42&sort=price_asc
  N->>A: GET /api/v1/products?category=men-shoes&size=42&sort=price_asc
  A->>R: GET cache key plp:{hash(query)}
  alt cache hit
    R-->>A: JSON
  else cache miss
    A->>P: SELECT ... (index trên category, price, available)
    P-->>A: rows
    A->>R: SET plp:{hash} TTL 60s
  end
  A-->>N: Page<ProductCard>
  N-->>B: HTML (SSR) + hydrate filter panel
```

### 5.2. Checkout & đặt hàng (ghi — ưu tiên nhất quán)

```mermaid
sequenceDiagram
  participant B as Browser
  participant A as API (Ordering)
  participant I as Inventory
  participant S as Stripe
  participant DB as PostgreSQL
  B->>A: POST /api/v1/checkout/orders (Idempotency-Key: k1)
  A->>DB: lookup idempotency_key k1
  alt đã có
    A-->>B: 201 (đơn cũ)
  else chưa có
    A->>A: tính giá ở server (Pricing)
    A->>I: reserve(lines, 15')
    I->>DB: BEGIN; UPDATE stock SET reserved=reserved+q WHERE sku=? AND on_hand-reserved>=q (mỗi dòng); COMMIT
    alt thiếu hàng
      I-->>A: InsufficientStock(skus)
      A-->>B: 409 INSUFFICIENT_STOCK
    else đủ hàng
      A->>DB: INSERT order (PENDING_PAYMENT); lưu response cho k1; COMMIT
      A-->>B: 201 {orderNumber, reservationExpiresAt} + cookie order_access
    end
  end
  Note over A,S: Stripe được gọi SAU khi đơn đã commit, ngoài mọi transaction (G4.06)
  B->>A: POST /api/v1/checkout/orders/{n}/payment (cookie order_access)
  A->>S: create PaymentIntent(amount, metadata.orderId, Idempotency-Key = orderId)
  S-->>A: id + clientSecret
  A->>DB: INSERT payment (PENDING) — transaction ngắn, không lưu clientSecret
  A-->>B: 200 {provider, clientSecret}
  B->>S: confirm card (Stripe Elements, thẻ không qua server ta)
  S->>A: webhook payment_intent.succeeded (ký HMAC)
  A->>A: verify signature, dedupe eventId
  A->>DB: BEGIN; order → PAID; payment SUCCEEDED; inventory commit; COMMIT
  A->>A: sau commit: OrderPaidEvent → xóa giỏ, email (outbox ở M6)
  A-->>S: 200
```

### 5.3. Reservation hết hạn

Job chạy mỗi phút (`@Scheduled` + ShedLock để chỉ 1 instance chạy):
`SELECT … FROM reservation WHERE status='ACTIVE' AND expires_at < now() FOR UPDATE SKIP LOCKED LIMIT 100` → với đơn thẻ, **hủy PaymentIntent trước** (ngoài transaction; Stripe báo đã `succeeded` thì xử lý như thanh toán thành công, `processing` thì để lần sau — BD-10, [ADR-0010](adr/0010-late-payment.md)) → release reservation → đơn `EXPIRED`.

## 6. Các quyết định xuyên suốt (Cross-cutting)

| Vấn đề | Cách làm |
|---|---|
| Xử lý lỗi | `@RestControllerAdvice` → `ProblemDetail` (RFC 9457), mã lỗi nghiệp vụ ổn định ([06](06-api-design.md#3-định-dạng-lỗi)) |
| Validation | Bean Validation ở DTO (format), bất biến ở domain (nghiệp vụ) |
| Transaction | `@Transactional` ở tầng application, không ở controller hay domain |
| Mapping | MapStruct (DTO ↔ domain ↔ JPA entity) |
| Cấu hình | `application.yml` + biến môi trường (12-factor), profile `local`, `test`, `staging`, `prod` |
| Thời gian | Lưu UTC (`timestamptz`), inject `Clock` để test được |
| ID | UUID v7 (sắp xếp theo thời gian) cho khóa chính; mã đơn dễ đọc riêng |
| Concurrency | Optimistic lock (`@Version`) cho cập nhật thông thường; conditional update / `SELECT … FOR UPDATE` cho tồn kho |
| Logging / tracing | Xem [11](11-observability.md) |
| Bảo mật | Xem [08](08-security.md) |

## 7. Lộ trình tiến hóa kiến trúc

| Mốc | Kiến trúc |
|---|---|
| M0 | Domain thuần Java + unit test (không Spring, không DB) cho Catalog, Inventory, Pricing, Order state machine |
| M1–M5 | Modular monolith + PostgreSQL + Redis + Next.js; Docker Compose; CI |
| M6 | Thêm outbox + broker; OpenSearch cho search; worker tách process |
| M7 | Hardening bảo mật |
| M8 | Drop: hàng đợi ảo trên Redis, rate limit, scale ngang 2–3 instance, load test |
| M9 | (Tùy chọn) tách `search` và `notification` thành service riêng; Kubernetes; Terraform |

Tiêu chí tách một module thành microservice (ghi vào ADR khi làm): có **nhu cầu scale khác biệt** đo được, hoặc **chu kỳ deploy khác biệt**, hoặc **công nghệ khác** (search). Không tách chỉ vì "trông pro hơn".
