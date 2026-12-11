# 14 — Cấu trúc source Backend và Coding Convention

| | |
|---|---|
| **Đọc trước** | [04 Kiến trúc](04-architecture.md), [G1.08 Clean code](file:///D:/LearningSE/Lessons/gd1-cong-cu/08-clean-code.md), [G3.07 Kiến trúc phân tầng](file:///D:/LearningSE/Lessons/gd3-thiet-ke/07-kien-truc-phan-tang.md), [G4.03 Spring Boot](file:///D:/LearningSE/Lessons/gd4-backend/03-spring-boot.md) |
| **Áp dụng** | Mọi code trong `backend/`. Luật nào kiểm tra được bằng công cụ thì **phải** có công cụ kiểm tra (Spotless, ArchUnit, JaCoCo, CI). |

Kiến trúc: **Modular Monolith**, chia module theo bounded context (DDD). Bên trong mỗi module là **Hexagonal / Ports & Adapters**.

---

## 1. Cấu trúc tổng thể `backend/`

```
backend/
├── pom.xml                          Khai báo dependency, plugin, version Java, ngưỡng coverage
├── mvnw, mvnw.cmd                   Maven Wrapper: build không cần cài Maven (Linux/Mac, Windows)
├── .mvn/wrapper/                    Cấu hình wrapper (phiên bản Maven được tải về)
├── Dockerfile                       (M5) Build image multi-stage
└── src/
    ├── main/
    │   ├── java/com/strideshop/
    │   │   ├── StrideShopApplication.java   Điểm khởi động Spring Boot (@SpringBootApplication)
    │   │   ├── shared/                      Shared kernel + hạ tầng dùng chung (mục 3)
    │   │   ├── catalog/                     Module: sản phẩm, danh mục
    │   │   ├── inventory/                   Module: tồn kho, reservation
    │   │   ├── pricing/                     Module: tính giá, mã giảm giá
    │   │   ├── cart/                        Module: giỏ hàng
    │   │   ├── ordering/                    Module: checkout, đơn hàng
    │   │   ├── payment/                     Module: adapter Stripe, webhook, refund
    │   │   ├── customer/                    Module: tài khoản, địa chỉ, xác thực
    │   │   ├── review/  wishlist/           Module phụ
    │   │   ├── search/                      Module: read model cho lọc/tìm kiếm
    │   │   ├── notification/                Module: gửi email
    │   │   └── admin/                       BFF cho trang quản trị (chỉ gọi các module qua api/)
    │   └── resources/
    │       ├── application.yml              Cấu hình mặc định, mọi giá trị nhạy cảm lấy từ biến môi trường
    │       ├── application-local.yml        Ghi đè cho máy dev (DB local, log dễ đọc)
    │       ├── db/migration/                Flyway: V1__catalog.sql, V2__inventory.sql… (chỉ thêm, không sửa)
    │       ├── db/seed/                     Dữ liệu giả cho local (profile local)
    │       └── logback-spring.xml           Log JSON ở staging/prod, dạng text ở local
    └── test/
        ├── java/com/strideshop/
        │   ├── ArchitectureTest.java        Luật kiến trúc (ArchUnit)
        │   ├── <module>/domain/…Test.java   Unit test domain (không Spring, không DB)
        │   ├── <module>/application/…Test.java  Unit test use case (port được mock/fake)
        │   ├── <module>/infrastructure/…IT.java Integration test với PostgreSQL thật (Testcontainers)
        │   ├── <module>/web/…ControllerTest.java API test (MockMvc)
        │   └── support/                     @IntegrationTest, PostgresTestcontainer, Test Data Builder, fake Clock
        └── resources/                       application-test.yml (profile `test`), file JSON mẫu, webhook payload mẫu
```

> Hiện tại (M1, sau INF-05): tầng `domain` của `shared`, `catalog`, `inventory`, `pricing`, `ordering`, `cart`; khung Spring Boot (`StrideShopApplication`, `shared/config/ClockConfig`, `application*.yml`). Các tầng `api`, `application`, `infrastructure`, `web` và các module còn lại xuất hiện dần trong M1.

---

## 2. Cấu trúc **một module** (ví dụ `ordering`)

Mọi module dùng **cùng một khuôn** để vào module nào cũng biết file nằm đâu.

```
ordering/
├── api/                                     ① Cửa duy nhất cho module khác
│   ├── OrderingApi.java                         interface: findOrderSummary(OrderNumber)…
│   ├── OrderSummary.java                        DTO public (record), không lộ entity domain
│   └── event/
│       ├── OrderPaid.java                       Event public cho module khác (record, thì quá khứ),
│       └── OrderCancelled.java                  chuyển từ OrderEvent nội bộ của domain
│
├── domain/                                  ② Trái tim: quy tắc nghiệp vụ, Java thuần
│   ├── Order.java                               Aggregate root: mọi thay đổi trạng thái đi qua đây
│   ├── OrderLine.java                           Value object (record): snapshot tên/màu/size/giá
│   ├── OrderStatus.java                         Enum + bảng chuyển trạng thái hợp lệ
│   ├── OrderId.java, OrderNumber.java           Value object định danh
│   ├── ShippingAddress.java                     Value object
│   ├── OrderEvent.java                          Domain event nội bộ (sealed), lấy ra qua Order.pullEvents()
│   └── InvalidOrderTransitionException.java     Lỗi nghiệp vụ, extends DomainException
│
├── application/                             ③ Use case: điều phối, transaction, không chứa quy tắc
│   ├── PlaceOrderService.java                   Một class = một use case; @Transactional ở đây
│   ├── PlaceOrderCommand.java                   Input của use case (record)
│   ├── PlaceOrderResult.java                    Output (record)
│   ├── CancelOrderService.java
│   ├── GetOrderQuery.java                       Use case chỉ đọc (readOnly transaction)
│   └── port/
│       ├── OrderRepository.java                 Port ra (driven): domain cần lưu Order
│       ├── InventoryPort.java                   Port ra: cần reserve tồn kho
│       └── PaymentPort.java                     Port ra: cần tạo PaymentIntent
│
├── infrastructure/                          ④ Adapter: cài đặt port bằng công nghệ cụ thể
│   ├── persistence/
│   │   ├── OrderJpaEntity.java                  @Entity, chỉ ánh xạ bảng, không có logic
│   │   ├── OrderLineJpaEntity.java
│   │   ├── OrderJpaRepository.java              Spring Data interface
│   │   ├── JpaOrderRepository.java              implements OrderRepository (port)
│   │   └── OrderPersistenceMapper.java          Domain ↔ JPA entity (MapStruct)
│   ├── inventory/
│   │   └── InventoryApiAdapter.java             implements InventoryPort, gọi inventory.api
│   ├── payment/
│   │   └── StripePaymentAdapter.java            implements PaymentPort
│   └── messaging/
│       └── ReservationExpiredListener.java      Nghe event của inventory (job hết hạn reservation chạy bên inventory), chuyển đơn sang EXPIRED
│
├── web/                                     ⑤ Adapter vào (driving): HTTP
│   ├── CheckoutController.java                  @RestController: nhận request, gọi use case, trả response
│   ├── OrderController.java
│   ├── dto/
│   │   ├── PlaceOrderRequest.java               record + Bean Validation (@NotBlank, @Email…)
│   │   └── OrderResponse.java                   record trả về client
│   └── OrderWebMapper.java                      Request → Command, Result → Response
│
└── OrderingModuleConfig.java                ⑥ (tùy chọn) @Configuration: khai báo bean của module
```

### Ai được phụ thuộc vào ai

```
web ──► application ──► domain ◄── infrastructure
             │                          ▲
             └── port (interface) ──────┘ (infrastructure implements port)

Module khác ──► ordering.api   (KHÔNG được vào ordering.domain / application / infrastructure)
```

| Tầng | Được import | Không được import | Annotation Spring |
|---|---|---|---|
| `domain` | `shared.domain`, JDK | Spring, JPA, Jackson, tầng khác | **Không có** |
| `application` | `domain`, `port`, `shared`, `*.api` của module khác | `web`, `infrastructure` | `@Service`, `@Transactional` |
| `infrastructure` | `domain`, `application.port`, Spring, JPA, SDK ngoài | `web` | `@Repository`, `@Component`, `@Entity` |
| `web` | `application`, `shared.web` | `infrastructure`, `domain` (*) | `@RestController` |
| `api` | `shared.domain` | Mọi tầng khác của chính module | — |

(*) Controller không trả entity domain ra ngoài; luôn đi qua DTO.

### Một request chạy qua các file thế nào

`POST /api/v1/checkout/orders`
1. `CheckoutController` nhận `PlaceOrderRequest`, Bean Validation kiểm tra định dạng.
2. `OrderWebMapper` đổi thành `PlaceOrderCommand`.
3. `PlaceOrderService` (transaction bắt đầu) gọi `InventoryPort.reserve(...)`, gọi `Order.place(...)` để domain kiểm tra quy tắc, gọi `OrderRepository.save(order)`.
4. `JpaOrderRepository` dùng `OrderPersistenceMapper` đổi sang `OrderJpaEntity` và lưu.
5. Transaction commit, rồi mới gọi `PaymentPort` (không gọi HTTP bên ngoài khi đang giữ lock).
6. Controller trả `201 Created` + `OrderResponse`.
7. Nếu domain ném `DomainException`, `GlobalExceptionHandler` (ở `shared/web`) đổi thành `ProblemDetail` với `code`.

---

## 3. `shared/` — dùng chung, giữ thật nhỏ

```
shared/
├── domain/            Money, Email, SkuId, DomainException, DomainEvent (Java thuần)
├── web/               GlobalExceptionHandler, RequestIdFilter, IdempotencyFilter, PageResponse
├── security/          SecurityConfig, JwtConfig, CurrentUser resolver
├── persistence/       BaseJpaEntity (created_at, updated_at, version), UUID v7 generator
├── outbox/            (M6) OutboxEvent, OutboxRelay
└── config/            ClockConfig (inject Clock), JacksonConfig
```

Chỉ đưa vào `shared` thứ mà **≥ 2 module** thật sự cần. Đừng biến nó thành "utils" chứa mọi thứ.

---

## 4. Quy ước đặt tên

### 4.1. Package và file

| Loại | Quy tắc | Ví dụ |
|---|---|---|
| Package | `com.strideshop.<module>.<tầng>`, chữ thường, số ít | `com.strideshop.ordering.application` |
| Aggregate / entity | Danh từ nghiệp vụ, không hậu tố | `Order`, `Product`, `StockItem` |
| Value object | Danh từ, thường là `record` | `Money`, `OrderNumber`, `Size` |
| ID | `<Tên>Id` | `OrderId`, `SkuId` |
| Lỗi nghiệp vụ | `<Vấn đề>Exception extends DomainException` | `InsufficientStockException` |
| Use case ghi | `<Động từ><Danh từ>Service` | `PlaceOrderService`, `CancelOrderService` |
| Use case đọc | `Get…Query`, `Search…Query` | `GetOrderQuery` |
| Input / output use case | `…Command`, `…Result` | `PlaceOrderCommand` |
| Port | Danh từ vai trò, không tiền tố `I` | `OrderRepository`, `PaymentPort` |
| Adapter | `<Công nghệ><Port>` | `JpaOrderRepository`, `StripePaymentAdapter` |
| JPA entity | `<Tên>JpaEntity` | `OrderJpaEntity` (tách khỏi `Order` domain) |
| Controller | `<Tài nguyên>Controller` | `CheckoutController` |
| DTO HTTP | `…Request`, `…Response` | `PlaceOrderRequest` |
| Mapper | `<Ngữ cảnh>Mapper` | `OrderPersistenceMapper` |
| Domain event | Thì quá khứ | `OrderPaid`, `StockChanged` |
| Config | `…Config`, `…Properties` | `StripeProperties` |

### 4.2. Method

| Loại | Quy tắc | Ví dụ |
|---|---|---|
| Hành vi domain | Động từ nghiệp vụ, không setter | `order.markPaid(ref)`, `stock.reserve(2)` (không dùng `setStatus`) |
| Getter | Kiểu record, không tiền tố `get` | `order.status()`, `money.amountMinor()` |
| Boolean | `is…`, `has…`, `can…` | `isOnSale()`, `canTransitionTo()` |
| Factory | `of`, `from`, `newId`, hoặc tên nghiệp vụ | `Money.ofMinor`, `Product.draft` |
| Repository | `findBy…` trả `Optional`, `save`, `existsBy…` | `findByNumber(OrderNumber)` |

### 4.3. Test

| Loại | Tên file | Chạy bởi |
|---|---|---|
| Unit | `<Class>Test.java` | Surefire (`./mvnw test`) |
| Integration | `<Class>IT.java`, đánh dấu `@IntegrationTest` (PostgreSQL thật qua Testcontainers, dùng chung 1 context) | Failsafe (`./mvnw verify`), cần Docker |
| Tên method | `<hànhĐộng>_<điềuKiện>_<kếtQuả>` hoặc câu ngắn | `reserve_moreThanAvailable_throws` |
| Cấu trúc | **Arrange / Act / Assert**, cách bằng dòng trống; nhóm bằng `@Nested` | xem `StockItemTest` |

---

## 5. Coding convention

### 5.1. Định dạng

- **Google Java Style**, chạy tự động bằng Spotless + google-java-format. Không tranh luận về format trong review.
  - Sửa: `./mvnw spotless:apply`. CI fail nếu chưa format.
- Thụt lề 2 khoảng trắng, tối đa 100 ký tự/dòng, không dùng wildcard import (`import java.util.*`).
- File, comment code, tên biến: **tiếng Anh**. Tài liệu `docs/`: tiếng Việt.

### 5.2. Domain

| Quy tắc | Lý do |
|---|---|
| Không annotation framework trong `domain` | Test nhanh, đổi công nghệ không ảnh hưởng nghiệp vụ (ArchUnit kiểm tra) |
| Không setter public; thay đổi qua method nghiệp vụ | Bất biến luôn được kiểm tra ở một chỗ |
| Value object là `record` bất biến, validate trong compact constructor | Không thể tạo ra object sai |
| Collection trả ra ngoài là bản read-only (`Collections.unmodifiableList`) | Không ai sửa lén từ bên ngoài |
| Tiền dùng `Money` (long đơn vị nhỏ nhất), không `double`/`float` | Không sai số làm tròn |
| Thời gian: `Instant` (UTC), truyền `now`/`Clock` từ ngoài vào | Test được, không phụ thuộc giờ máy |
| Constructor entity con để package-private; tạo qua aggregate root | `product.addColorway(...)`, không `new Colorway(...)` |
| Comment Javadoc ghi **vì sao** và mã yêu cầu (FR-…), không lặp lại code | Truy vết yêu cầu |
| Không dùng Lombok trong `domain`; value object là `record`, aggregate tự viết getter cần mở | `record` đã thay `@Value`/`@Getter`; aggregate cố ý không mở mọi field |
| Không có `@Entity` trong `domain`; JPA entity tách riêng ở `infrastructure/persistence` (mục 5.2.1) | Giữ bất biến của aggregate |

#### 5.2.1. Vì sao JPA entity tách khỏi domain

DDD, Hexagonal và Clean Architecture là **ý tưởng để mượn**, không phải luật tuyệt đối — annotation không tự động là sai. Ranh giới ở dự án này được chọn theo **cái giá** của từng loại:

| Loại annotation trong domain | Cái giá | Quyết định |
|---|---|---|
| Sinh code lúc biên dịch (Lombok) | Gần như không; không phụ thuộc runtime | Không cần, vì `record` đã đủ gọn |
| Spring (`@Component`…) | Nhỏ: domain test gần Spring hơn | Không dùng; domain service tạo bằng `new` hoặc khai báo bean ở `application` |
| JPA (`@Entity`, `@OneToMany`…) | **Lớn**: JPA đòi constructor không tham số, field không `final`, Hibernate ghi thẳng vào field khi load (bỏ qua kiểm tra), proxy lazy và `LazyInitializationException` lọt vào nghiệp vụ; `record` không làm entity được | **Tách**: `…JpaEntity` + mapper ở `infrastructure/persistence` |

Cái giá của việc tách là thêm entity + mapper cho mỗi aggregate. Đáng trả với `catalog`, `inventory`, `ordering`, `pricing`, `cart` vì đây là nơi có bất biến nghiệp vụ. **Ngoại lệ được phép**: module chỉ là CRUD, không có quy tắc nghiệp vụ (ví dụ `wishlist`), có thể dùng thẳng JPA entity mà không có tầng `domain` — ghi lý do trong PR.

### 5.3. Null, Optional, lỗi

| Tình huống | Cách làm |
|---|---|
| Tham số bắt buộc của **domain** | `Objects.requireNonNull(x, "x")` ở constructor, compact constructor của `record`, factory, hoặc khi **lưu** tham số vào field. Không kiểm tra thêm trong method nếu tham số được dùng ngay dòng sau hoặc được truyền vào constructor đã tự kiểm tra (NPE của Java 14+ đã ghi rõ biến nào null) |
| Tham số có thể null | Không kiểm tra — việc **không** có `requireNonNull` cho biết field đó tùy chọn (ví dụ `NewOrder.customerId` của guest) |
| Tầng `application`, `infrastructure`, `web` | Không rải `requireNonNull`: input HTTP đã qua Bean Validation, dữ liệu DB đã qua `NOT NULL`, bean Spring được inject qua constructor |
| Giá trị có thể không có | Trả `Optional<T>`; **không** dùng `Optional` làm field hay tham số |
| Lỗi lập trình (truyền số âm, null) | `IllegalArgumentException` / `IllegalStateException` → HTTP 500 nếu lọt ra (là bug) |
| Vi phạm quy tắc nghiệp vụ | `DomainException` (hoặc lớp con) có `code` ổn định → HTTP 4xx |
| Không bắt `Exception` chung chung | Trừ ở `GlobalExceptionHandler` |
| Không nuốt lỗi | Không có `catch (…) {}` rỗng |

### 5.4. Spring (từ M1)

| Quy tắc | Ví dụ / lý do |
|---|---|
| Constructor injection, field `private final` (Lombok `@RequiredArgsConstructor` được phép) | Không `@Autowired` lên field |
| `@Transactional` chỉ ở `application`; query dùng `readOnly = true` | Ranh giới transaction rõ ràng |
| Không gọi HTTP bên ngoài trong transaction | Tránh giữ lock lâu |
| Controller mỏng: validate → map → gọi use case → map | Không có `if` nghiệp vụ trong controller |
| Không trả `JpaEntity` hay domain entity ra HTTP | Luôn qua `…Response` |
| Cấu hình qua `@ConfigurationProperties` (record) | Không rải `@Value` khắp nơi |
| Không đặt secret trong `application*.yml` | Dùng biến môi trường `${STRIPE_SECRET_KEY}` |
| Hạn chế Lombok: chỉ `@RequiredArgsConstructor`, `@Slf4j` | Domain dùng record thay `@Data` |

### 5.5. Logging

- Dùng SLF4J có placeholder: `log.info("order.placed orderNumber={} total={}", n, total)`, không nối chuỗi.
- `INFO` cho sự kiện nghiệp vụ, `WARN` cho lỗi nghiệp vụ có thể xảy ra, `ERROR` chỉ khi cần người xử lý.
- **Không log** mật khẩu, token, email, địa chỉ, body checkout ([11](11-observability.md)).
- Domain không log; log ở `application`/`infrastructure`.

### 5.6. Database

| Quy tắc | Ví dụ |
|---|---|
| Bảng, cột: `snake_case`, bảng số ít | `order_line`, `created_at` |
| Khóa chính `id uuid`; khóa ngoại `<bảng>_id` | `product_id` |
| Index: `ix_<bảng>_<cột>`; unique: `uk_…`; check: `ck_…` | `ix_reservation_active_expiry` |
| Migration: `V<n>__<mô_tả>.sql`, không sửa file đã merge | `V4__add_promotion.sql` |
| Mỗi module chỉ đọc/ghi bảng của mình | Không JOIN chéo module trong code nghiệp vụ |

### 5.7. API

Xem [06 Thiết kế API](06-api-design.md): `/api/v1`, danh từ số nhiều kebab-case, JSON camelCase, lỗi `ProblemDetail` + `code`.

### 5.8. Git

Xem [10 DevOps §1](10-devops.md#1-quy-trình-git): trunk-based, nhánh `feat/<STORY>-<mô-tả>`, Conventional Commits có mã yêu cầu, gộp PR bằng rebase.

---

## 6. Checklist khi thêm một tính năng

1. Yêu cầu đã có mã FR trong [02](02-srs.md) và acceptance criteria?
2. Quy tắc nghiệp vụ nằm trong `domain`, có unit test trước (TDD)?
3. Use case mới là một class `…Service` trong `application`, có `@Transactional` đúng chỗ?
4. Cần DB/HTTP ngoài → khai báo **port** trong `application/port`, cài đặt trong `infrastructure`?
5. Cần gọi module khác → qua `<module>.api`, không import thẳng?
6. Controller chỉ map, DTO có Bean Validation?
7. Lỗi nghiệp vụ có `code` và đã thêm vào danh mục mã lỗi trong [06](06-api-design.md#3-định-dạng-lỗi)?
8. Có migration Flyway mới nếu đổi schema?
9. `./mvnw verify` xanh (format, ArchUnit, coverage)?

## 7. Công cụ kiểm tra tự động

| Luật | Công cụ | Trạng thái |
|---|---|---|
| Format Google Java Style | Spotless (`verify`) | ✅ Đang chạy |
| Domain không phụ thuộc framework | ArchUnit `domainIsFrameworkFree` | ✅ |
| Module chỉ gọi nhau qua `api`/`shared` | ArchUnit `modulesOnlyTalkThroughApi` | ✅ |
| Không phụ thuộc vòng giữa module | ArchUnit `noCycles` | ✅ |
| Coverage ≥ 80% | JaCoCo (`verify`) | ✅ |
| Luật phân tầng web → application → domain ← infrastructure | ArchUnit `layersPointInwards` (có test bằng fixture: `LayeredArchitectureRuleTest`) | ✅ |
| Lỗi tiềm ẩn | SpotBugs / SonarCloud | ⏳ M4 |
