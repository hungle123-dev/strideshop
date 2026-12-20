# 14 — Cấu trúc source Backend và Coding Convention

| | |
|---|---|
| **Đọc trước** | [04 Kiến trúc](04-architecture.md), [G1.08 Clean code](file:///D:/LearningSE/Lessons/gd1-cong-cu/08-clean-code.md), [G3.07 Kiến trúc phân tầng](file:///D:/LearningSE/Lessons/gd3-thiet-ke/07-kien-truc-phan-tang.md), [G4.03 Spring Boot](file:///D:/LearningSE/Lessons/gd4-backend/03-spring-boot.md) |
| **Áp dụng** | Mọi code trong `backend/`. Luật nào kiểm tra được bằng công cụ thì **phải** có công cụ kiểm tra (Spotless, ArchUnit, JaCoCo, CI). |
| **Khuôn mẫu** | Hexagonal bản gọn — [ADR-0007](adr/0007-lean-hexagonal-style.md). |
| **Template từng file** | [15 Template mẫu backend](15-backend-code-templates.md): mỗi loại file (aggregate, use case, adapter, controller, test…) một mẫu để chép. Lựa chọn riêng và lý do ở [15 §6](15-backend-code-templates.md#6-lựa-chọn-riêng-và-lý-do). |

Kiến trúc: **Modular Monolith**, chia module theo bounded context. Bên trong mỗi module chia ba tầng `domain` / `application` / `infrastructure` theo ý tưởng Hexagonal (port & adapter). DDD và Hexagonal là **ý tưởng để mượn**, không phải luật: chỉ giữ những gì giúp code dễ đọc và dễ test.

---

## 1. Cấu trúc tổng thể `backend/`

```
backend/
├── pom.xml                          Dependency, plugin, Java 21, ngưỡng coverage/mutation
├── lombok.config                    Đánh dấu code Lombok sinh ra là @Generated (JaCoCo bỏ qua)
├── mvnw, mvnw.cmd, .mvn/            Maven Wrapper
└── src/
    ├── main/
    │   ├── java/com/strideshop/
    │   │   ├── StrideShopApplication.java   Điểm khởi động Spring Boot
    │   │   ├── common/                      Dùng chung mọi module (mục 3)
    │   │   ├── catalog/                     Module: sản phẩm, danh mục
    │   │   ├── inventory/                   Module: tồn kho, giữ hàng
    │   │   ├── pricing/                     Module: tính giá, mã giảm giá
    │   │   ├── cart/                        Module: giỏ hàng
    │   │   ├── ordering/                    Module: checkout, đơn hàng, giữ hàng hết hạn
    │   │   ├── payment/                     Module: thanh toán, lần thử, cổng, hoàn tiền (ARCH-01, ADR-0012)
    │   │   ├── identity/                    Module: tài khoản, đăng nhập, phiên, quên mật khẩu (ADR-0011)
    │   │   ├── customer/                    Module: sổ địa chỉ (ADR-0011)
    │   │   ├── search/                      Module: PLP, read model đọc catalog + inventory (ADR-0008); tìm theo chữ, đếm facet trên chỉ mục riêng `search.listing`, job dựng lại mỗi phút (ADR-0017)
    │   │   ├── devseed/                     Sinh dữ liệu giả (use case + port + adapter JDBC, runner chỉ chạy ở profile `seed`); công cụ dev, không phải module nghiệp vụ
    │   │   ├── notification/                Email đơn hàng (NOTI-01): nghe event của ordering, đọc đơn qua `ordering.application`, mẫu ở `resources/templates/mail/`; không có domain, không có bảng
    │   │   └── review/, …                   ⏳ M6b trở đi, theo bản đồ ở ADR-0011
    │   └── resources/
    │       ├── application.yml, application-local.yml
    │       └── db/migration/                Flyway: V1__catalog.sql… (chỉ thêm, không sửa)
    └── test/
        ├── java/com/strideshop/
        │   ├── ArchitectureTest.java        Luật kiến trúc (ArchUnit)
        │   ├── <module>/domain/…Test.java   Unit test domain (không Spring, không DB)
        │   ├── <module>/application/…Test.java  Unit test service (port được mock)
        │   ├── <module>/infrastructure/…IT.java Integration test với PostgreSQL thật (Testcontainers)
        │   └── support/                     @IntegrationTest, PostgresTestcontainer
        └── resources/application-test.yml
```

> Hiện tại (sau M5): chín module trên đều đủ ba tầng, cùng danh sách `MODULES` trong `ArchitectureTest`.

---

## 2. Cấu trúc **một module**

Mọi module dùng **cùng một khuôn**, vào module nào cũng biết file nằm đâu:

```
ordering/
├── domain/
│   ├── model/                    Aggregate, entity con, enum, value object nhỏ
│   │   ├── Order.java                Aggregate root (class + Lombok), mọi đổi trạng thái đi qua đây
│   │   ├── OrderLine.java            Giá trị nhỏ, bất biến → record
│   │   ├── OrderStatus.java          Enum + bảng chuyển trạng thái
│   │   └── ShippingAddress.java
│   ├── event/                    Domain event (record, thì quá khứ): OrderPaidEvent…
│   ├── exception/                Mỗi lỗi nghiệp vụ một class: InvalidOrderTransitionException…
│   └── service/                  Domain service khi quy tắc không thuộc riêng một aggregate (vd PriceCalculator)
│
├── application/
│   ├── dto/                      PlaceOrderCommand (input), OrderDetailView (output) — record
│   ├── port/
│   │   ├── driving/              Use case: interface PlaceOrderUseCase { PlacedOrderView place(PlaceOrderCommand) }
│   │   └── driven/               Thứ application cần từ bên ngoài: OrderRepositoryPort, OrderNumberPort
│   └── service/                  PlaceOrderService implements PlaceOrderUseCase (@Service, @Transactional)
│
└── infrastructure/
    ├── persistence/
    │   ├── entity/               OrderJpaEntity (@Entity, Lombok @Getter @Setter, extends AuditEntity)
    │   └── repository/           OrderJpaRepository (Spring Data)
    ├── adapter/                  OrderPersistenceAdapter implements OrderRepositoryPort (tự map entity ↔ domain)
    │                             OrderReportJdbcAdapter — truy vấn đọc phức tạp bằng JdbcClient
    ├── event/                    Bên nhận event: `…Consumer` qua outbox, `…Listener` đồng bộ (event của module khác: chỉ import `<module khác>.domain.event`)
    ├── scheduler/                Job chạy nền: chỉ @Scheduled + @SchedulerLock rồi gọi use case (ReservationExpiryJob, ORD-07)
    └── restapi/                  OrderController (trả ResponseEntity<UIApiResponse<…>> hoặc UIPageResponse)
        │                         AdminOrderController: API cho staff (/api/v1/admin/**) cũng đặt ở module
        │                         sở hữu nghiệp vụ, không có module `admin` (ADR-0011)
        └── uidto/                PlaceOrderRequest (record + Bean Validation)
            └── response/         OrderDetailResponse.from(view) — JSON trả ra, tách khỏi View
```

### Ai được phụ thuộc vào ai

```
infrastructure ──► application ──► domain
 (restapi, adapter)   (service, port)
```

| Tầng | Được import | Không được import | Annotation Spring |
|---|---|---|---|
| `domain` | `common.domain`, JDK, Lombok | Spring, JPA, `application`, `infrastructure`, module khác | **Không có** |
| `application` | `domain` của mình, `common`, `application` của module khác | `infrastructure` (của bất kỳ module nào) | `@Service`, `@Transactional` |
| `infrastructure` | `application`, `domain` của mình, `domain.event` của module khác (listener), Spring, JPA, JDBC | `domain.model`/`exception`/`service` và `infrastructure` của module khác | `@RestController`, `@Component`, `@Entity` |

Module khác chỉ gọi nhau qua **`application`** (use case hoặc port), không vào thẳng `domain`/`infrastructure` của nhau. Ngoại lệ duy nhất: listener trong `infrastructure/event` được nghe domain event của module khác — vì vậy event **chỉ mang kiểu thường** (UUID, String, số; enum đổi thành `name()`). ArchUnit kiểm tra (mục 7).

- Module A cần **hỏi** module B mà B đã gọi A (gọi ngược là vòng phụ thuộc): A khai báo port **driven** trong `A.application.port.driven`, B cài đặt nó bằng adapter trong `B.infrastructure.adapter`. Phụ thuộc vẫn một chiều B → A. Ví dụ CART-06: dọn giỏ cần biết giỏ nào đang có đơn thẻ chờ trả; `cart.application.port.driven.OpenCheckoutPort`, cài đặt ở `ordering.infrastructure.adapter.OpenCheckoutJdbcAdapter`. Port chỉ mang kiểu thường như DTO dưới đây.
- DTO đi qua ranh giới module (Command, View của use case mà module khác gọi) cũng chỉ mang kiểu thường: `PaymentAttemptView.provider` là `String`, không phải enum `payment.domain.model.PaymentProvider`, vì `ordering.infrastructure` không được import `payment.domain.model`.
- Phản ứng phụ của một event là một `EventConsumer` trong `infrastructure/event`, nhận qua **outbox** rồi RabbitMQ, sau commit, ít nhất một lần ([ADR-0014](adr/0014-transactional-outbox.md), [ADR-0015](adr/0015-rabbitmq-after-outbox.md)). Queue được tạo tự động. Mỗi bên nhận làm đúng một việc và chạy trong transaction riêng có sẵn, cùng với dấu chống trùng; không tự viết `@TransactionalEventListener`. `name()` nằm trong DB và là tên queue nên không đổi. Bên nhận làm việc **ngoài DB** (gửi email) trả `worksOutsideDatabase() = true`: chạy không transaction, làm xong mới ghi dấu bằng transaction ngắn, để không giữ kết nối DB trong lúc chờ máy chủ ngoài (NOTI-01, review A-2). Ngoại lệ có chủ đích: khi phản ứng phải commit cùng việc chính (thanh toán thành công → đơn `PAID` + trừ kho), listener dùng `@EventListener` đồng bộ, chạy trong transaction của bên phát, và use case nó gọi đòi `Propagation.MANDATORY` (`PaymentEventsListener` → `MarkOrderPaidUseCase`, [ADR-0012](adr/0012-payment-module.md)).

### Một request chạy qua các file thế nào

`POST /api/v1/checkout/orders`
1. `CheckoutController` (`infrastructure/restapi`) nhận `PlaceOrderRequest`, Bean Validation kiểm tra định dạng, đổi thành `PlaceOrderCommand`.
2. Controller gọi `placeOrder.place(command)` — `placeOrder` là `PlaceOrderUseCase`.
3. `PlaceOrderService` (`@Transactional`, không gọi mạng): lấy `now` từ `Clock`, so phiên bản giỏ và tổng tiền khách đã thấy, gọi `Order.place(...)` để domain kiểm tra quy tắc, giữ hàng, gọi `orders.save(order)` qua `OrderRepositoryPort`, trừ hàng đã đặt khỏi giỏ (`cart.RemovePurchasedItemsUseCase`, cùng transaction, [ADR-0016](adr/0016-cart-leaves-at-order.md)), mở thanh toán (`payment.OpenPaymentUseCase`, đơn thẻ), publish `order.pullDomainEvents()`, rồi lưu câu trả lời cho `Idempotency-Key`. Use case nào phải gọi cổng thanh toán (hủy đơn chờ, job hết hạn) thì theo mẫu "điều phối không transaction + một bước có transaction" ở [docs/15](15-backend-code-templates.md).
4. `OrderPersistenceAdapter` dựng `OrderJpaEntity` từ `Order` và lưu bằng `OrderJpaRepository`.
5. Controller trả `201 Created` + `PlacedOrderResponse`.
6. Domain ném lỗi nghiệp vụ → exception handler đổi thành `ProblemDetail` có `code` ([06 §3](06-api-design.md#3-định-dạng-lỗi)).

---

## 3. `common/` — dùng chung, giữ nhỏ

Gồm:

```
common/
├── application/       dto/MoneyView (tiền)
├── config/            ClockConfig (bean Clock), AsyncConfig (@Async, chờ việc dở khi tắt app), OpenApiConfig
├── job/               SchedulingConfig (@EnableScheduling + ShedLock, bảng common.shedlock), job dùng chung (IdempotencyKeyCleanupJob)
├── domain/
│   ├── model/         Entity, AggregateRoot (gom domain event), Money, Email
│   ├── event/         DomainEvent, DomainEventPublisher
│   ├── error/         DomainException + ValidationException (400) / UnauthenticatedException (401) / ForbiddenException (403) / ResourceNotFoundException (404) / ResourceConflictException (409) / UnprocessableException (422) / ServiceUnavailableException (503)
│   └── util/          Preconditions, StringUtils, SecretTokens (token ngẫu nhiên + SHA-256)
├── jpa/               entity/AuditEntity (createdAt, updatedAt), ConstraintViolations (lỗi DB này có phải do constraint X không)
├── messaging/event/   SpringDomainEventPublisher (DomainEventPublisher → listener đồng bộ + outbox)
├── messaging/outbox/  EventConsumer, EventSubscriptions (ai nhận gì), OutboxWriter, OutboxRelay, OutboxJobs (ADR-0014);
│                      EventTopology (queue), EventBroker (gửi), EventReceiver (nhận, thử lại) (ADR-0015)
└── web/               GlobalExceptionHandler (lỗi → problem+json), RequestIdFilter, CookieValues, SignedInAccount;
                       idempotency/ (IdempotencyFilter, ORD-04; IdempotentResponseRecorder, TD-14);
                       request/UIPageRequestInput (page đếm từ 1, kẹp pageSize), response/UIApiResponse, UIPageResponse
```

Chỉ đưa vào `common` thứ mà **≥ 2 module** thật sự cần.

---

## 4. Quy ước đặt tên

| Loại | Quy tắc | Ví dụ |
|---|---|---|
| Package | `com.strideshop.<module>.<tầng>.<loại>` | `com.strideshop.ordering.domain.model` |
| Aggregate / entity | Danh từ nghiệp vụ | `Order`, `Product`, `StockItem` |
| Id | Kiểu thường (`UUID`), **không** bọc thành `OrderId` | `UUID id`, `UUID skuId` |
| Lỗi nghiệp vụ | `<Vấn đề>Exception` kế thừa một trong bảy nhánh của `common.domain.error` (503 chỉ cho lỗi tạm thời mà gọi lại có thể qua, như cổng thanh toán lỗi) | `StockShortageException extends ResourceConflictException` |
| Domain event | `<Việc đã xảy ra>Event`, record | `OrderPaidEvent` |
| Use case | `<Động từ><Danh từ>UseCase` (interface) + `…Service` (class) | `PlaceOrderUseCase`, `PlaceOrderService` |
| Input / output use case | `…Command` / `…Query`, `…View` | `PlaceOrderCommand`, `OrderDetailView` |
| Port ra | `…RepositoryPort`, `…Port`, `…ReadPort` | `OrderRepositoryPort`, `PaymentProviderPort` |
| Adapter | `…PersistenceAdapter`, `…JdbcAdapter`, `…Adapter` | `ProductPersistenceAdapter` |
| JPA | `…JpaEntity`, `…JpaRepository` | `ProductJpaEntity` |
| Controller / DTO HTTP | `…Controller`, `…Request` | `ProductController`, `CreateProductRequest` |

| Method | Quy tắc | Ví dụ |
|---|---|---|
| Hành vi domain | Động từ nghiệp vụ, không setter | `order.markPaid(ref, now)`, `reservation.commit()` |
| Getter | Lombok `getX()` / `isX()`; record giữ `x()` | `order.getStatus()`, `money.amountMinor()` |
| Tạo mới | Factory nghiệp vụ, tự sinh id | `Product.draft(...)`, `Order.place(...)` |
| Dựng lại từ DB | `X.builder()...build()` (Lombok `@Builder` trên `rehydrate`) | xem mục 5.2 |
| Tìm | `findX(...)` trả `Optional` | `product.findColorway(code)` |

Test: `<Class>Test` (unit, Surefire), `<Class>IT` (Testcontainers, Failsafe). Tên method `<hànhĐộng>_<điềuKiện>` hoặc câu ngắn; Arrange / Act / Assert cách bằng dòng trống; nhóm bằng `@Nested`.

---

## 5. Coding convention

### 5.1. Định dạng

- google-java-format kiểu **AOSP** (thụt 4 khoảng trắng), thứ tự import `java, javax, jakarta, org, com, static`. Chạy `./mvnw spotless:apply`; `verify` fail nếu chưa format.
- Tên class/biến/method: tiếng Anh. Javadoc và comment: tiếng Việt, ngắn, ghi **vì sao** và mã yêu cầu (FR-…).

### 5.2. Domain

Mẫu aggregate:

```java
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends AggregateRoot<UUID> {

    private UUID id;
    private String name;
    private ProductStatus status;
    private List<Colorway> colorways = new ArrayList<>();

    @Builder
    private static Product rehydrate(UUID id, String name, ProductStatus status, List<Colorway> colorways) {
        Product product = new Product();
        product.id = id;
        // ... gán từng field, collection null → rỗng
        return product;
    }

    public static Product draft(String name, ...) {        // tạo mới: kiểm tra đầu vào ở đây
        Preconditions.requireNotBlank(name, "name");
        return Product.builder().id(UUID.randomUUID()).name(name.strip()).status(DRAFT).build();
    }

    public void publish(Instant now) { ... }               // hành vi nghiệp vụ, không setter

    public List<Colorway> getColorways() {                 // collection trả ra là bản read-only
        return Collections.unmodifiableList(colorways);
    }
}
```

| Quy tắc | Lý do |
|---|---|
| Aggregate và entity con là **class + Lombok** (`@Getter`, `@NoArgsConstructor(PROTECTED)`, `@Builder` trên `rehydrate`) | Ít boilerplate, mọi aggregate cùng một hình dạng |
| Giá trị nhỏ, bất biến (`Money`, `Size`, `OrderLine`, `CartLine`) là `record` | Không có vòng đời riêng, so sánh bằng giá trị |
| `builder()` chỉ dùng trong factory của chính class và trong adapter dựng lại từ DB | Code nghiệp vụ tạo object qua factory để luôn được kiểm tra |
| Không setter public | Quy tắc nằm ở một chỗ |
| Không Spring, không JPA trong `domain` | Test domain không cần Spring; JPA tách ra `…JpaEntity` (ArchUnit kiểm tra) |
| Tiền dùng `Money` (long đơn vị nhỏ nhất) | Không sai số làm tròn |
| Thời gian: service lấy `Instant.now(clock)` rồi truyền `now` vào domain | Test cố định được giờ |
| Domain event: `registerEvent(...)` trong aggregate, service gọi `pullDomainEvents()` sau khi lưu | Event chỉ phát khi đã lưu được |

### 5.3. Kiểm tra đầu vào và lỗi

| Tình huống | Cách làm |
|---|---|
| Tham số bắt buộc ở factory / method nghiệp vụ nhận dữ liệu từ ngoài | `Preconditions.requireNonNull(x, "x")`, `Preconditions.requireNotBlank(s, "s")` → `IllegalArgumentException` |
| Còn lại (method private, `rehydrate`, tầng application/infrastructure) | **Không** rải kiểm tra null: HTTP đã qua Bean Validation, DB đã có `NOT NULL` |
| Vi phạm quy tắc nghiệp vụ | Exception riêng trong `<module>/domain/exception`, kế thừa `ValidationException` / `UnauthenticatedException` / `ForbiddenException` / `ResourceNotFoundException` / `ResourceConflictException` / `UnprocessableException` / `ServiceUnavailableException`, có `code` ổn định ([06 §3](06-api-design.md#3-định-dạng-lỗi)) |
| Giá trị có thể không có | Getter Lombok trả `null`; method tìm kiếm trả `Optional` |
| Không bắt `Exception` chung chung, không `catch` rỗng | Trừ exception handler |

### 5.4. Spring

| Quy tắc | Ví dụ / lý do |
|---|---|
| Constructor injection qua Lombok `@RequiredArgsConstructor`, field `private final` | Không `@Autowired` lên field |
| `@Transactional` ở service của `application`; query dùng `readOnly = true` | Ranh giới transaction rõ |
| Persistence adapter cũng có `@Transactional`, nhưng chỉ ở method cần: `save` (nhiều bước đọc rồi ghi) và method đọc entity có collection lazy | Service có transaction thì adapter nhập chung; service cố ý không có (gọi mạng, băm mật khẩu) thì adapter tự mở một cái ngắn. Câu hỏi một lệnh như `existsBy…` thì không cần |
| Không gọi HTTP bên ngoài trong transaction | Tránh giữ lock lâu |
| Controller mỏng: validate → đổi sang Command → gọi use case | Không có `if` nghiệp vụ trong controller |
| Không trả `JpaEntity` hay domain ra HTTP | Luôn qua `…View` |
| Cấu hình qua `@ConfigurationProperties` (record); secret từ biến môi trường | |
| Logging: `@Slf4j`, placeholder `{}`; không log mật khẩu, token, email, địa chỉ ([11](11-observability.md)); domain không log | |

### 5.5. Persistence

| Quy tắc | Ghi chú |
|---|---|
| Mặc định ghi aggregate qua JPA. Adapter load `…JpaEntity`, set field từ domain, `save` | Hibernate tự tính phần thay đổi; không cần class mapper |
| Adapter tự map entity ↔ domain (method `toDomain`, `toEntity` private), không có class mapper riêng | Bớt một lớp |
| Truy vấn đọc phức tạp (lọc nhiều điều kiện, đếm theo facet, báo cáo) dùng `JdbcClient` + SQL trong adapter `…JdbcAdapter`, trả thẳng `…View` | Thấy đúng câu SQL chạy, không dựng aggregate chỉ để đọc |
| Không có hai đường cùng **ghi** một bảng (JPA và SQL tay) | Trừ câu `UPDATE` nguyên tử cho tồn kho (ADR-0005) và cột đếm `colorway.sold_count` (`ColorwaySalesJdbcAdapter`; entity không map cột này) |
| `cart.wishlist_item` chỉ có một đường ghi qua `WishlistJdbcAdapter` (WISH-01) | Mỗi dòng độc lập theo tài khoản và mã phối màu. `INSERT … ON CONFLICT DO NOTHING` gộp cả lô và giữ thời điểm lưu cũ khi hai tab cùng thêm. `DELETE` chỉ xóa đúng cặp khóa. `WishlistJdbcAdapterIT` kiểm tra hai giao dịch đồng thời. Giỏ hàng vẫn dùng JPA |
| Bảng dẫn xuất, dựng lại từ bảng khác theo lô (không phải aggregate), ghi bằng một câu SQL theo tập trong `…JdbcAdapter`, không có entity | `search.listing`, `search.word` (`SearchIndexJdbcAdapter`, ADR-0017): upsert cả nghìn dòng qua JPA chậm và không cần domain |
| Bảng, cột `snake_case`, bảng số ít; constraint `pk_/fk_/uk_/ck_/ix_` | [05](05-database-design.md) |
| Migration `V<n>__<mô_tả>.sql`, không sửa file đã merge | |
| Mỗi module chỉ đọc/ghi schema của mình | Không JOIN chéo module |

### 5.6. API và Git

- API: [06 Thiết kế API](06-api-design.md) — `/api/v1`, JSON camelCase, lỗi `ProblemDetail` + `code`.
- Git: [10 DevOps §1](10-devops.md#1-quy-trình-git) — nhánh `feat/<STORY>-<mô-tả>`, Conventional Commits, gộp PR bằng rebase.

---

## 6. Checklist khi thêm một tính năng

1. Yêu cầu có mã FR trong [02](02-srs.md) và acceptance criteria?
2. Quy tắc nghiệp vụ nằm trong `domain`, có unit test?
3. Use case mới: `…UseCase` (interface) + `…Service`, `@Transactional` đúng chỗ?
4. Cần DB/HTTP ngoài → port trong `application/port/driven`, cài đặt trong `infrastructure/adapter`?
5. Gọi module khác qua `application` của module đó, không import `domain`/`infrastructure` của nó?
6. Lỗi nghiệp vụ có exception riêng + `code`, đã thêm vào danh mục mã lỗi ở [06](06-api-design.md#3-định-dạng-lỗi)?
7. Đổi schema → migration Flyway mới?
8. `./mvnw verify` xanh (format, ArchUnit, coverage)?

## 7. Công cụ kiểm tra tự động

| Luật | Công cụ | Trạng thái |
|---|---|---|
| Format AOSP + thứ tự import | Spotless (`verify`) | ✅ |
| Domain không dùng Spring/JPA | ArchUnit `domains_do_not_use_spring_or_jpa` | ✅ |
| Domain không phụ thuộc `application`/`infrastructure` | ArchUnit `domains_do_not_depend_on_outer_layers` | ✅ |
| Application không phụ thuộc `infrastructure` | ArchUnit `applications_do_not_depend_on_infrastructure` | ✅ |
| Domain của module không dùng module khác | ArchUnit `module_domains_stay_local` | ✅ |
| Application chỉ dùng module khác qua `application` của nó | ArchUnit `applications_use_other_modules_only_through_their_application` | ✅ |
| Infrastructure chỉ được nghe `domain.event` của module khác | ArchUnit `infrastructure_may_listen_to_other_modules_domain_events_only` | ✅ |
| Coverage ≥ 80% | JaCoCo (`verify`) | ✅ |
| Mutation score domain ≥ 80% | PIT (job CI riêng) | ✅ |
| Module không phụ thuộc vòng; `common` không biết module nào | ArchUnit `modules_have_no_dependency_cycles`, `common_does_not_depend_on_modules` | ✅ |
| Lỗi tiềm ẩn | SpotBugs / SonarCloud | Chưa dùng, chưa có mốc |
