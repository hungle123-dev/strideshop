# 04 — Kiến trúc hệ thống

| | |
|---|---|
| **Đọc trước** | [G3.06 UML/C4/ERD](file:///D:/LearningSE/Lessons/gd3-thiet-ke/06-uml-c4-erd.md), [G3.07 Kiến trúc phân tầng/Hexagonal](file:///D:/LearningSE/Lessons/gd3-thiet-ke/07-kien-truc-phan-tang.md), [G3.08 Monolith vs Microservices](file:///D:/LearningSE/Lessons/gd3-thiet-ke/08-monolith-microservices.md), [G4.03 Spring Boot](file:///D:/LearningSE/Lessons/gd4-backend/03-spring-boot.md) |
| **ADR liên quan** | [0001 Modular monolith](adr/0001-modular-monolith.md), [0002 PostgreSQL](adr/0002-postgresql.md), [0003 JWT + refresh cookie](adr/0003-auth-jwt-refresh-cookie.md), [0004 Rendering Next.js](adr/0004-nextjs-rendering.md), [0005 Reserve tồn kho](adr/0005-inventory-reservation.md), [0011 Bounded context](adr/0011-bounded-contexts.md), [0012 Module payment](adr/0012-payment-module.md) |

## 1. Các động lực kiến trúc (Architecture drivers)

| Driver | Từ yêu cầu | Ảnh hưởng tới kiến trúc |
|---|---|---|
| Một người phát triển, thời gian hạn chế | Vision §6 | Modular monolith, 1 repo, 1 DB |
| Không oversell | NFR-CONS-01 | Transaction + lock ở DB, reservation |
| SEO + tốc độ tải | NFR-SEO-01, NFR-PERF-03 | Next.js SSR/ISR, CDN cho ảnh |
| Đọc nhiều hơn ghi rất nhiều (≈ 100:1) | Bản chất e-commerce | Cache ở Next.js, read model cho search |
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
  ss -.->|OIDC, M7| google
```

## 3. C4 — Level 2: Container

Nét liền là thứ đang chạy (sau M5); nét đứt là thiết kế cho các mốc sau.

```mermaid
flowchart LR
  user((Browser))
  subgraph Edge
    cdn[Cloudflare + nginx<br/>HTTPS, basic auth ở staging]
  end
  subgraph Frontend
    web[Next.js App<br/>SSR / cache components<br/>Node 22]
  end
  subgraph Backend
    api[StrideShop API<br/>Spring Boot 4, Java 21<br/>Modular monolith, gồm cả job nền]
  end
  subgraph Data
    pg[(PostgreSQL 16)]
    redis[(Redis<br/>rate limit M7, hàng đợi Drop M8)]
    s3[(Object storage<br/>S3 API: SeaweedFS ở dev/test, R2 ở staging)]
    mq[[RabbitMQ]]
  end
  user --> cdn --> web
  cdn -->|/api/*| api
  web -->|REST, server-side fetch| api
  api --> pg
  api --> s3
  web -->|/media/*| s3
  api -.-> redis
  api <-->|outbox, queue| mq
```

| Container | Công nghệ | Vì sao |
|---|---|---|
| **Next.js App** | Next.js 16 App Router (Cache Components), Node 22, TS | SSR + cache cho SEO; React Server Components giảm JS gửi về client |
| **API** | Spring Boot 4 ([ADR-0006](adr/0006-spring-boot-4.md)), Java 21 (virtual threads) | Mục tiêu học; hệ sinh thái mạnh (JPA, Security, Actuator) |
| **PostgreSQL** | 16 | ACID, row lock, JSONB cho thuộc tính động, full-text cơ bản |
| **Redis** (⏳ M7) | 7 | Rate limit (token bucket, M7), hàng đợi ảo Drop (M8) |
| **Object storage** | S3 API: SeaweedFS (dev, test), Cloudflare R2 (staging, prod) | Ảnh sản phẩm, upload qua presigned URL (từ M5, ADM-02) |
| **OpenSearch** (⏳ chỉ khi SRCH-01 ở M6 đo PostgreSQL không đạt) | — | Faceted search, fuzzy, autocomplete |
| **agent-service** (từ AI-1) | Python | Gọi mô hình AI, RAG, agent; không chứa nghiệp vụ, gọi API qua công cụ MCP (AI-2) |
| **Message broker** | RabbitMQ 4 ([ADR-0015](adr/0015-rabbitmq-after-outbox.md)) | Nhận event từ outbox, mỗi bên nhận một queue, thử lại và queue lỗi riêng (EVT-02) |

**Tiến hóa theo mốc**: M1–M4 chạy với `web + api + postgres` (+ Mailpit cho email); M5 thêm nginx và object storage; M6 thêm RabbitMQ; Redis tới M7 (rate limit) và M8 (Drop), cache hiện là cache của Next.js. Không thêm OpenSearch trước khi có nhu cầu đo được (YAGNI). RabbitMQ là ngoại lệ có chủ đích, để học: outbox một mình đã đủ cho một app (M6 plan Q-2).

## 4. C4 — Level 3: Component (bên trong API)

### 4.1. Cấu trúc module (modular monolith)

Mỗi bounded context một module ([03 §1](03-domain-model.md#1-subdomain-bounded-context-context-map), [ADR-0011](adr/0011-bounded-contexts.md)). Cột chú thích ghi rõ cái nào là bounded context (BC), cái nào không.

```
backend/
└── src/main/java/com/strideshop/
    ├── StrideShopApplication.java
    ├── common/                      shared kernel: Money, Email, AggregateRoot, DomainException, web (lỗi, phân trang, idempotency, cookie), job (ShedLock)
    ├── catalog/                     BC Catalog                      ✅ M1
    │   ├── domain/                  ← model/ (Product, Colorway, Sku), exception/, event/ — KHÔNG phụ thuộc Spring
    │   ├── application/             ← dto/, port/driving (…UseCase), port/driven (…RepositoryPort), service/
    │   └── infrastructure/          ← persistence/ (JPA entity, repository), adapter/, restapi/ (controller), event/, scheduler/
    ├── pricing/                     BC Pricing & Promotion          ✅ M0 (domain), dùng ở checkout M3
    ├── inventory/                   BC Inventory (+ kiểm kê, đối soát kho)            ✅ M1
    ├── cart/                        BC Shopping: giỏ (+ wishlist ở M6)                 ✅ M2
    ├── ordering/                    BC Ordering: đơn, trạng thái, hết hạn, thay đơn  ✅ M3
    ├── payment/                     BC Payment: lần thử trả, cổng, webhook, hoàn tiền, đối soát  ✅ M3 (ARCH-01)
    ├── identity/                    BC Identity & Access: tài khoản, đăng nhập, vai trò (cả staff)  ✅ M4
    ├── customer/                    BC Customer: sổ địa chỉ          ✅ M4 (CUS-01)
    ├── review/                      BC Review                        ⏳ M6b
    ├── fulfillment/                 BC, khi tích hợp GHN (TD-13)     ⏳
    ├── loyalty/, drop/              BC                               ⏳ M8
    ├── search/                      không phải BC: read model PLP (ADR-0008)   ✅ M1; M6 full-text, facet; AI-1 hybrid
    ├── notification/                không phải BC: gửi email (generic)        ⏳ M6 (hiện tại: OrderNotificationPort ghi log trong ordering; identity tự gửi mail đặt lại mật khẩu)
    └── devseed/                     không phải BC: công cụ sinh dữ liệu dev
```

- **Không có module `admin`**: staff/admin là vai trò trong Identity. Use case của staff ở module sở hữu nghiệp vụ, controller ở `restapi` của module đó dưới `/api/v1/admin/**` (ví dụ `ordering/infrastructure/restapi/AdminOrderController`); trang admin (TD-03) gọi các endpoint đó.
- **Không có module `wishlist`**: wishlist là aggregate trong Shopping (`cart`).
- Thanh toán là module riêng từ ARCH-01 ([ADR-0012](adr/0012-payment-module.md)): `ordering` gọi `payment.application` (mở, bắt đầu, chốt, đóng thanh toán), `payment` báo lại bằng `PaymentSucceededEvent`. Cổng thanh toán là hệ thống ngoài sau port `PaymentProviderPort`.

### 4.2. Hexagonal trong mỗi module

```
            ┌──────────────── module "ordering" ───────────────────────────────┐
  HTTP ───► │ infrastructure/restapi (CheckoutController)                       │
            │     │                                                             │
            │     ▼                                                             │
            │ application/service (PlaceOrderService, StartCardPaymentService)  │
            │     │  ──► inventory.application.port.driving.ReserveStockUseCase (gọi thẳng use case của module kia)
            │     │  ──► payment.application.port.driving.StartPaymentAttemptUseCase
            │     │  ──► cart.application.port.driving.RemovePurchasedItemsUseCase
            │     │  ──► port/driven: OrderRepositoryPort ──► infrastructure/adapter (JPA)
            │     ▼                                                             │
            │ domain (Order, OrderStatus, rules)                                │
            └───────────────────────────────────────────────────────────────────┘
```

Gọi module khác **không** qua port driven + adapter riêng: dùng thẳng interface `…UseCase` ở `application/port/driving` của module đó ([ADR-0007](adr/0007-lean-hexagonal-style.md)). Port driven chỉ dành cho thứ nằm ngoài ứng dụng (DB, Stripe, mail).

**Luật phụ thuộc** (kiểm tra tự động bằng ArchUnit):
- `domain` không import `org.springframework.*`, `jakarta.persistence.*`.
- `infrastructure` (controller, adapter) → `application` (service, port) → `domain`.
- Module A chỉ gọi `B.application` (use case, port), không được import `B.domain`, `B.infrastructure` (ArchUnit, [14 §7](14-backend-structure-conventions.md#7-công-cụ-kiểm-tra-tự-động); khuôn theo [ADR-0007](adr/0007-lean-hexagonal-style.md)).
- Tránh chu trình phụ thuộc giữa module; module cần phản ứng với module khác thì nghe domain event của nó.

Trích `backend/src/test/java/com/strideshop/ArchitectureTest.java` (bản đầy đủ có thêm luật theo tầng):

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

> [Spring Modulith](https://spring.io/projects/spring-modulith) cũng kiểm tra được ranh giới module và lưu event vào bảng (≈ outbox). Project chọn ArchUnit và tự viết outbox ([ADR-0014](adr/0014-transactional-outbox.md)) để hiểu cơ chế.

### 4.3. Cấu trúc monorepo

```
strideshop/
├── backend/            Spring Boot (Maven), Dockerfile
├── frontend/           Next.js (pnpm), Dockerfile
├── e2e/                Playwright
├── infra/
│   ├── docker/         Compose cho máy dev và cho cả hệ thống chạy từ image
│   ├── staging/        Compose, nginx, script deploy/backup của staging
│   └── k8s/, terraform/   ⏳ M9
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
  participant C as Cache của Next.js
  participant A as API
  participant P as PostgreSQL
  B->>N: GET /categories/men-shoes?size=42&sort=price_asc
  N->>C: searchProducts(bộ lọc) — 'use cache', tag product-lists
  alt còn mới (dưới 60 giây)
    C-->>N: kết quả cũ
  else hết hạn hoặc vừa bị xóa tag
    N->>A: GET /api/v1/products?category=men-shoes&size=42&sort=price_asc
    A->>P: một câu đếm + một câu lấy trang (module search, SQL viết tay)
    P-->>A: rows
    A-->>N: UIPageResponse
    N->>C: lưu lại
  end
  N-->>B: HTML (stream) + JS cho bộ lọc
```

API không có cache riêng: mỗi request tới API là một lần đọc PostgreSQL. Admin sửa sản phẩm thì web xóa tag nên cửa hàng đổi ngay ([07](07-frontend.md), `refresh-shop.server.ts`).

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
  alt đã có response
    A-->>B: 201 (response cũ, không chạy lại)
  else chưa có
    A->>DB: ghi k1 = IN_PROGRESS (commit riêng, để request song song cùng key thấy)
    Note over A,DB: BEGIN — từ đây tới COMMIT là một transaction (PlaceOrderService)
    A->>DB: đọc giỏ, tính giá; khác expectedCartVersion → 409 CART_CHANGED; khác expectedTotal → 409 PRICE_CHANGED
    A->>I: lock(mọi SKU của giỏ)
    A->>DB: lấy mã đơn (khóa bộ đếm của năm)
    A->>I: reserve(lines)
    I->>DB: UPDATE stock_item SET reserved = reserved + q WHERE sku_id = ? AND on_hand - reserved >= q
    alt thiếu hàng ở bất kỳ dòng nào
      I-->>A: StockShortageException(shortages)
      Note over A,DB: ROLLBACK: không giữ hàng, không đơn, giỏ nguyên
      A-->>B: 409 INSUFFICIENT_STOCK
    else đủ hàng
      A->>DB: INSERT đơn; trừ hàng đã đặt khỏi giỏ (UPDATE cart … WHERE version = …: tab khác vừa đặt → 409 CART_CHANGED, ADR-0016)
      A->>DB: COD: trừ kho ngay; thẻ: INSERT payment.payment (AWAITING)
      A->>DB: INSERT outbox_event; lưu response cho k1
      Note over A,DB: COMMIT
      A-->>B: 201 {orderNumber, reservationExpiresAt} + cookie order_access (khách vãng lai)
    end
  end
  Note over A,S: Stripe được gọi SAU khi đơn đã commit, ngoài mọi transaction (G4.06)
  B->>A: POST /api/v1/checkout/orders/{n}/payment (cookie order_access, hoặc access token của chủ đơn)
  A->>A: ordering kiểm quyền xem đơn → payment.startAttempt(orderId)
  A->>S: create PaymentIntent(amount, metadata, Idempotency-Key = paymentId-1)
  S-->>A: id + clientSecret
  A->>DB: INSERT payment_attempt (OPEN) — transaction ngắn, không lưu clientSecret
  A-->>B: 200 {provider, clientSecret}
  B->>S: confirm card (Stripe Elements, thẻ không qua server ta)
  S->>A: webhook payment_intent.succeeded (ký HMAC)
  A->>A: payment: verify signature
  A->>DB: BEGIN; dedupe eventId; attempt SUCCEEDED, payment PAID → PaymentSucceededEvent → ordering (đồng bộ): order PAID, inventory commit; COMMIT
  A->>A: sau commit: OrderPaidEvent → xác nhận, cộng số bán (qua outbox, ADR-0014); giỏ đã đúng từ lúc đặt
  A-->>S: 200
```

**Thứ tự khóa.** Đặt lại giỏ, khách hủy đơn chờ và job hết hạn có thể cùng đóng một đơn chờ tiền, nên đều khóa theo một chiều: dòng tồn kho → thanh toán → đơn. Đi ngược chiều là deadlock (REV-06). Các đường còn lại ở [05 §5](05-database-design.md#5-concurrency-cho-tồn-kho-trái-tim-của-hệ-thống).

### 5.3. Reservation hết hạn

Job ở `ordering` chạy mỗi phút (`@Scheduled(fixedDelay)` + ShedLock để chỉ 1 instance chạy):

1. `inventory`: `SELECT order_id FROM inventory.reservation WHERE status='ACTIVE' AND expires_at <= now ORDER BY expires_at LIMIT 50`.
2. Mỗi đơn, ngoài transaction: `payment.settle(orderId)` hỏi cổng từng lần thử còn mở; còn chờ khách thì hủy. Kết quả `PAID` (tiền đã về: đi đúng đường của webhook), `UNDECIDED` (đang xử lý hoặc cổng lỗi: để lần sau), `CLOSABLE` (BD-10, [ADR-0010](adr/0010-late-payment.md)).
3. `CLOSABLE` → một transaction: đọc lại đơn, khóa dòng tồn kho, `payment.close` (từ chối nếu vừa có lần thử mới), nhả reservation, đơn `EXPIRED`.

Đặt đơn mới từ cùng giỏ (BD-09) đi cùng bước 2–3 với đơn chờ cũ, trong transaction đặt đơn mới.

## 6. Các quyết định xuyên suốt (Cross-cutting)

| Vấn đề | Cách làm |
|---|---|
| Xử lý lỗi | `@RestControllerAdvice` → `ProblemDetail` (RFC 9457), mã lỗi nghiệp vụ ổn định ([06](06-api-design.md#3-định-dạng-lỗi)) |
| Validation | Bean Validation ở DTO (format), bất biến ở domain (nghiệp vụ) |
| Transaction | `@Transactional` ở tầng application, không ở controller hay domain |
| Mapping | Viết tay: adapter tự map entity ↔ domain, `View.from(...)`, `Response.from(...)`; không MapStruct ([14 §5.5](14-backend-structure-conventions.md#55-persistence)) |
| Cấu hình | `application.yml` + biến môi trường (12-factor), profile `local`, `test`, `staging`, `prod` |
| Thời gian | Lưu UTC (`timestamptz`), inject `Clock` để test được |
| ID | UUID ngẫu nhiên (`UUID.randomUUID()`) do domain sinh làm khóa chính; mã đơn dễ đọc riêng |
| Concurrency | Optimistic lock (`@Version`) cho cập nhật thông thường; conditional update / `SELECT … FOR UPDATE` cho tồn kho |
| Logging / tracing | Xem [11](11-observability.md) |
| Bảo mật | Xem [08](08-security.md) |

## 7. Lộ trình tiến hóa kiến trúc

| Mốc | Kiến trúc |
|---|---|
| M0 | Domain thuần Java + unit test (không Spring, không DB) cho Catalog, Inventory, Pricing, Order state machine |
| M1–M5 | Modular monolith + PostgreSQL + Next.js; Docker Compose; CI; M5: image, nginx, object storage |
| M6 | Thêm outbox + RabbitMQ; tìm kiếm full-text, facet trên PostgreSQL |
| AI-1 | pgvector, hybrid search trong `search`; thêm agent-service (Python) |
| M6b | Module `review`; trả hàng trong `ordering`, mã giảm giá trong `pricing` |
| M7 | Hardening bảo mật; Redis cho rate limit |
| AI-2 | MCP server trong API; agent có token hẹp, ghi dữ liệu qua đề xuất và xác nhận |
| M8 | Drop: hàng đợi ảo trên Redis, scale ngang 2–3 instance, load test |
| AI-3 | Agent phân tích trên lớp số liệu chỉ đọc |
| M9 | (Tùy chọn) tách `search` và `notification` thành service riêng; Kubernetes; Terraform |

Tiêu chí tách một module thành microservice (ghi vào ADR khi làm): có **nhu cầu scale khác biệt** đo được, hoặc **chu kỳ deploy khác biệt**, hoặc **công nghệ khác** (search). Không tách chỉ vì "trông pro hơn".
