# 15 — Template mẫu cho từng loại file backend

| | |
|---|---|
| **Đọc trước** | [14 Cấu trúc source và convention](14-backend-structure-conventions.md), [ADR-0007](adr/0007-lean-hexagonal-style.md) |
| **Cách dùng** | Thêm file mới thì tìm đúng loại file ở bảng mục 1, mở file mẫu (đã có trong repo) hoặc chép template ở mục tương ứng rồi đổi tên. Không tự nghĩ ra hình dạng khác. |

Ví dụ xuyên suốt: module `catalog`, luồng admin **tạo sản phẩm** (ghi) và **xem sản phẩm theo id** (đọc). Những file đánh dấu ✅ **đã có trong repo**, đọc thẳng file đó. Template trong tài liệu này là bản rút gọn để thấy hình dạng; code thật của luồng này (ADM-01) nhiều hơn vì có `version`, ai sửa, sản phẩm nháp.

---

## 1. Bảng tra: loại file → nằm đâu → mẫu

| # | Loại file | Đường dẫn | Mẫu |
|---|---|---|---|
| 1 | Aggregate root | `<module>/domain/model/X.java` | ✅ [`Product`](../backend/src/main/java/com/strideshop/catalog/domain/model/Product.java), [`Order`](../backend/src/main/java/com/strideshop/ordering/domain/model/Order.java) |
| 2 | Entity con trong aggregate | `<module>/domain/model/` | ✅ [`Colorway`](../backend/src/main/java/com/strideshop/catalog/domain/model/Colorway.java), [`Sku`](../backend/src/main/java/com/strideshop/catalog/domain/model/Sku.java) |
| 3 | Giá trị nhỏ bất biến (record) | `<module>/domain/model/` | ✅ [`Size`](../backend/src/main/java/com/strideshop/catalog/domain/model/Size.java), [`OrderLine`](../backend/src/main/java/com/strideshop/ordering/domain/model/OrderLine.java), [`Money`](../backend/src/main/java/com/strideshop/common/domain/model/Money.java) |
| 4 | Enum (có / không có quy tắc) | `<module>/domain/model/` | ✅ [`ProductStatus`](../backend/src/main/java/com/strideshop/catalog/domain/model/ProductStatus.java), [`OrderStatus`](../backend/src/main/java/com/strideshop/ordering/domain/model/OrderStatus.java) |
| 5 | Exception nghiệp vụ | `<module>/domain/exception/` | ✅ [`DuplicateColorwayException`](../backend/src/main/java/com/strideshop/catalog/domain/exception/DuplicateColorwayException.java), [`StockShortageException`](../backend/src/main/java/com/strideshop/inventory/domain/exception/StockShortageException.java) (kèm dữ liệu qua `details()`) |
| 6 | Domain event | `<module>/domain/event/` | ✅ [`OrderPaidEvent`](../backend/src/main/java/com/strideshop/ordering/domain/event/OrderPaidEvent.java) |
| 7 | Domain service | `<module>/domain/service/` | ✅ [`PriceCalculator`](../backend/src/main/java/com/strideshop/pricing/domain/service/PriceCalculator.java) |
| 8 | Test domain | `test/.../<module>/domain/model/XTest.java` | ✅ [`ProductTest`](../backend/src/test/java/com/strideshop/catalog/domain/model/ProductTest.java) |
| 9 | Command / View | `<module>/application/dto/` | View: ✅ [`CategoryNodeView`](../backend/src/main/java/com/strideshop/catalog/application/dto/CategoryNodeView.java); Command: ✅ [`CreateProductCommand`](../backend/src/main/java/com/strideshop/catalog/application/dto/CreateProductCommand.java), [§3.1](#31-command-và-view) |
| 10 | Use case ghi (interface) | `<module>/application/port/driving/` | ✅ [`CreateProductUseCase`](../backend/src/main/java/com/strideshop/catalog/application/port/driving/CreateProductUseCase.java), [§3.2](#32-use-case-interface) |
| 11 | Use case đọc (interface) | `<module>/application/port/driving/` | ✅ [`CategoryQueryUseCase`](../backend/src/main/java/com/strideshop/catalog/application/port/driving/CategoryQueryUseCase.java) |
| 12 | Port ra (repository, read port) | `<module>/application/port/driven/` | ✅ [`ProductRepositoryPort`](../backend/src/main/java/com/strideshop/catalog/application/port/driven/ProductRepositoryPort.java); read port: ✅ [`ProductListingReadPort`](../backend/src/main/java/com/strideshop/search/application/port/driven/ProductListingReadPort.java) |
| 13 | Service | `<module>/application/service/` | Đọc: ✅ [`CategoryQueryService`](../backend/src/main/java/com/strideshop/catalog/application/service/CategoryQueryService.java); ghi: ✅ [`CreateProductService`](../backend/src/main/java/com/strideshop/catalog/application/service/CreateProductService.java), [§3.4](#34-service) |
| 14 | Test service | `test/.../<module>/application/service/` | ✅ [`CategoryQueryServiceTest`](../backend/src/test/java/com/strideshop/catalog/application/service/CategoryQueryServiceTest.java) |
| 15 | Base JPA entity | `common/jpa/entity/AuditEntity.java` | ✅ [`AuditEntity`](../backend/src/main/java/com/strideshop/common/jpa/entity/AuditEntity.java) |
| 16 | JPA entity | `<module>/infrastructure/persistence/entity/` | ✅ [`ProductJpaEntity`](../backend/src/main/java/com/strideshop/catalog/infrastructure/persistence/entity/ProductJpaEntity.java), [`ColorwayJpaEntity`](../backend/src/main/java/com/strideshop/catalog/infrastructure/persistence/entity/ColorwayJpaEntity.java) (ảnh, badge, mảng text) |
| 17 | Spring Data repository | `<module>/infrastructure/persistence/repository/` | ✅ [`ProductJpaRepository`](../backend/src/main/java/com/strideshop/catalog/infrastructure/persistence/repository/ProductJpaRepository.java) |
| 18 | Persistence adapter | `<module>/infrastructure/adapter/` | ✅ [`ProductPersistenceAdapter`](../backend/src/main/java/com/strideshop/catalog/infrastructure/adapter/ProductPersistenceAdapter.java) (aggregate nhiều tầng), [`CategoryPersistenceAdapter`](../backend/src/main/java/com/strideshop/catalog/infrastructure/adapter/CategoryPersistenceAdapter.java) (đơn giản) |
| 19 | JDBC read adapter | `<module>/infrastructure/adapter/` | ✅ [`ProductListingJdbcAdapter`](../backend/src/main/java/com/strideshop/search/infrastructure/adapter/ProductListingJdbcAdapter.java) (template §4.5 là bản rút gọn) |
| 20 | Controller + request/response | `<module>/infrastructure/restapi/` (+ `uidto/`, `uidto/response/`) | ✅ [`ProductSearchController`](../backend/src/main/java/com/strideshop/search/infrastructure/restapi/ProductSearchController.java) (phân trang), [`ProductController`](../backend/src/main/java/com/strideshop/catalog/infrastructure/restapi/ProductController.java) + [`ProductDetailResponse`](../backend/src/main/java/com/strideshop/catalog/infrastructure/restapi/uidto/response/ProductDetailResponse.java); request body: ✅ [`AdminProductController`](../backend/src/main/java/com/strideshop/catalog/infrastructure/restapi/AdminProductController.java), [§4.6](#46-controller-và-request) |
| 21 | Exception handler | `common/web/GlobalExceptionHandler.java` | ✅ [`GlobalExceptionHandler`](../backend/src/main/java/com/strideshop/common/web/GlobalExceptionHandler.java) (dùng chung, không cần viết thêm) |
| 22 | Bên nhận event | `<module>/infrastructure/event/` | ✅ [`PurchasedItemsConsumer`](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/PurchasedItemsConsumer.java) (qua outbox, sau commit), [`PaymentEventsListener`](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/PaymentEventsListener.java) (đồng bộ, cùng transaction); [§4.8](#48-publish-và-nghe-domain-event) |
| 23 | Test adapter (IT) | `test/.../<module>/infrastructure/adapter/…IT.java` | ✅ [`ProductPersistenceAdapterIT`](../backend/src/test/java/com/strideshop/catalog/infrastructure/adapter/ProductPersistenceAdapterIT.java) (kiểm tra chỉ ghi dòng đổi bằng `xmin`) |
| 24 | Test controller | `test/.../<module>/infrastructure/restapi/…ControllerTest.java` | ✅ [`CategoryControllerTest`](../backend/src/test/java/com/strideshop/catalog/infrastructure/restapi/CategoryControllerTest.java); IT xuyên DB → HTTP: ✅ [`CategoryTreeIT`](../backend/src/test/java/com/strideshop/catalog/infrastructure/restapi/CategoryTreeIT.java) |
| 25 | Migration | `resources/db/migration/V<n>__<mô_tả>.sql` | ✅ [`V1__catalog.sql`](../backend/src/main/resources/db/migration/V1__catalog.sql) |
| 26 | Job chạy nền | `<module>/infrastructure/scheduler/` (job dùng chung: `common/job/`) | ✅ [`ReservationExpiryJob`](../backend/src/main/java/com/strideshop/ordering/infrastructure/scheduler/ReservationExpiryJob.java): `@Scheduled` + `@SchedulerLock`, lấy `now` từ `Clock`, việc thật ở use case để test không cần chờ giờ; IT: [`ReservationExpiryIT`](../backend/src/test/java/com/strideshop/ordering/infrastructure/scheduler/ReservationExpiryIT.java) |
| 27 | Port tới hệ thống bên ngoài + adapter | `<module>/application/port/driven/` + `<module>/infrastructure/adapter/` | ✅ [`PaymentProviderPort`](../backend/src/main/java/com/strideshop/payment/application/port/driven/PaymentProviderPort.java) nói ngôn ngữ của module (lần thử, `OPEN`/`SUCCEEDED`…), không ngôn ngữ của cổng; [`StripePaymentProvider`](../backend/src/main/java/com/strideshop/payment/infrastructure/adapter/StripePaymentProvider.java) đổi qua lại, [`FakePaymentProvider`](../backend/src/main/java/com/strideshop/payment/infrastructure/adapter/FakePaymentProvider.java) cho test và máy không có key |
| 28 | Điều phối gọi mạng + bước có transaction | `<module>/application/service/` | ✅ [`StartPaymentAttemptService`](../backend/src/main/java/com/strideshop/payment/application/service/StartPaymentAttemptService.java) (không transaction) + [`PaymentRecorder`](../backend/src/main/java/com/strideshop/payment/application/service/PaymentRecorder.java) (mỗi method một transaction ngắn); [§3.4](#34-service) |

Thứ tự tạo file khi làm một tính năng: **migration → domain + test → dto → port → service + test → entity → repository → adapter + IT → controller + test**.

---

## 2. Tầng `domain` — tóm tắt khuôn (file mẫu đã có)

```java
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends AggregateRoot<UUID> {        // entity con: không extends gì

    private UUID id;                                       // id là UUID, domain tự sinh
    private String name;
    private ProductStatus status;
    private List<Colorway> colorways = new ArrayList<>();  // collection luôn khởi tạo

    @Builder                                               // builder() chỉ dùng trong factory + adapter
    private static Product rehydrate(UUID id, String name, ProductStatus status, List<Colorway> colorways) {
        Product product = new Product();
        product.id = id;
        product.name = name;
        product.status = status;
        product.colorways = colorways == null ? new ArrayList<>() : new ArrayList<>(colorways);
        return product;
    }

    public static Product draft(String name, ...) {        // factory: kiểm tra đầu vào ở đây
        Preconditions.requireNotBlank(name, "name");
        return Product.builder().id(UUID.randomUUID()).name(name.strip()).status(ProductStatus.DRAFT).build();
    }

    public void publish(Instant now) {                     // hành vi: động từ nghiệp vụ, nhận now từ ngoài
        if (...) {
            throw new ProductNotPublishableException(slug); // lỗi nghiệp vụ: exception riêng
        }
        status = ProductStatus.PUBLISHED;
    }

    public List<Colorway> getColorways() {                 // ghi đè getter Lombok cho collection
        return Collections.unmodifiableList(colorways);
    }
}
```

Exception:

```java
public class DuplicateColorwayException extends ResourceConflictException {   // 409; 400 = ValidationException; 404 = ResourceNotFoundException

    public DuplicateColorwayException(String productSlug, String colorwayCode) {
        super("DUPLICATE_COLORWAY", "Product " + productSlug + " already has colorway " + colorwayCode);
    }
}
```

Mã lỗi mới phải thêm vào danh mục ở [06 §3](06-api-design.md#3-định-dạng-lỗi).

Domain event (đi ra module khác nên **chỉ mang kiểu thường**, enum đổi thành `name()`):

```java
public record OrderPaidEvent(UUID eventId, Instant occurredAt, UUID orderId, String paymentRef)
        implements DomainEvent {

    public static OrderPaidEvent of(UUID orderId, String paymentRef, Instant occurredAt) {
        return new OrderPaidEvent(UUID.randomUUID(), occurredAt, orderId, paymentRef);
    }
}
// trong aggregate:  registerEvent(OrderPaidEvent.of(id, ref, now));
```

---

## 3. Tầng `application`

### 3.1. Command và View

```java
package com.strideshop.catalog.application.dto;

/** Input của use case tạo sản phẩm. Command được dùng enum của chính module. */
public record CreateProductCommand(String name, ProductLine line, Gender gender, UUID categoryId) {}
```

```java
package com.strideshop.catalog.application.dto;

/**
 * Sản phẩm trả ra ngoài module. Enum đổi thành String, tiền thành số + mã tiền: View không mang kiểu
 * của {@code domain.model}, vì module khác và controller đều dùng nó.
 */
@Builder
public record ProductView(
        UUID id, String slug, String name, String line, String gender, String status, Instant releasedAt) {

    public static ProductView from(Product product) {
        return ProductView.builder()
                .id(product.getId())
                .slug(product.getSlug())
                .name(product.getName())
                .line(product.getLine().name())
                .gender(product.getGender().name())
                .status(product.getStatus().name())
                .releasedAt(product.getReleasedAt())
                .build();
    }
}
```

### 3.2. Use case interface

Use case **ghi**: một interface cho mỗi thao tác, một method có tên nghiệp vụ (`place`, `settle`, `expire`…) hoặc `execute` khi tên interface đã nói đủ.

```java
package com.strideshop.catalog.application.port.driving;

public interface CreateProductUseCase {

    ProductView execute(CreateProductCommand command);
}
```

Use case **đọc**: gom các truy vấn của một tài nguyên vào một interface có nhiều method.

```java
package com.strideshop.catalog.application.port.driving;

public interface ProductQueryUseCase {

    ProductView getById(UUID id);
}
```

### 3.3. Port ra

Port **ghi** nhận và trả **domain**. Port **đọc phức tạp** (danh sách, lọc, báo cáo) trả thẳng **View**, không dựng aggregate.

```java
package com.strideshop.catalog.application.port.driven;

public interface ProductRepositoryPort {

    Product save(Product product);

    Optional<Product> findById(UUID id);

    Optional<Product> findBySlug(String slug);

    boolean existsBySlug(String slug);
}
```

```java
package com.strideshop.catalog.application.port.driven;

public interface ProductListingReadPort {

    List<ProductCardView> findPublished(int limit);
}
```

### 3.4. Service

Service ghi (một class cho mỗi use case ghi):

```java
package com.strideshop.catalog.application.service;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateProductService implements CreateProductUseCase {

    private final ProductRepositoryPort products;
    private final Clock clock;                       // cần giờ thì Instant.now(clock), không Instant.now()

    @Override
    @Transactional
    public ProductView execute(CreateProductCommand command) {
        Product product =
                Product.draft(command.name(), command.line(), command.gender(), command.categoryId());
        if (products.existsBySlug(product.getSlug())) {
            throw new ProductSlugTakenException(product.getSlug());   // 409 PRODUCT_SLUG_TAKEN: kiểm tra cần DB thì đặt ở service
        }
        Product saved = products.save(product);
        log.info("product.created id={} slug={}", saved.getId(), saved.getSlug());
        return ProductView.from(saved);
    }
}
```

Service đọc (một class cho cả interface query, `readOnly`):

```java
@Service
@RequiredArgsConstructor
public class ProductQueryService implements ProductQueryUseCase {

    private final ProductRepositoryPort products;

    @Override
    @Transactional(readOnly = true)
    public ProductView getById(UUID id) {
        return products.findById(id)
                .map(ProductView::from)
                .orElseThrow(() -> new ProductNotFoundException(id));     // code PRODUCT_NOT_FOUND
    }
}
```

Nếu aggregate có domain event: sau `save` gọi `eventPublisher.publishAll(saved.pullDomainEvents())` (§4.8).

**Use case có gọi mạng** (cổng thanh toán, sau này hãng vận chuyển): không giữ transaction trong lúc chờ mạng ([G4.06](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md)). Tách làm hai class: service điều phối **không** `@Transactional` gọi cổng, rồi gọi một bean khác mà mỗi method là một transaction ngắn chỉ ghi DB. Phải là bean khác (không phải method `private` cùng class) để `@Transactional` qua proxy có tác dụng. Giữa hai bước, tình hình có thể đổi, nên bước ghi đọc lại aggregate và để domain quyết định:

```java
@Service
@RequiredArgsConstructor
public class StartPaymentAttemptService implements StartPaymentAttemptUseCase {

    private final PaymentRepositoryPort payments;
    private final PaymentProviders providers;
    private final PaymentRecorder recorder;           // bean khác: mỗi method @Transactional

    @Override                                         // KHÔNG @Transactional
    public PaymentAttemptView start(UUID orderId) {
        Payment payment = load(orderId);
        if (!payment.isAcceptingAttempts()) {
            throw new PaymentClosedException(payment.getOrderNumber());
        }
        PaymentProviderPort provider = providers.forNewAttempt();
        ProviderAttemptView created = provider.createAttempt(/* key = paymentId-position */);  // mạng
        boolean accepting = recorder.recordAttempt(orderId, provider.provider(), created.providerRef());
        // … accepting == false: thanh toán vừa đóng trong lúc gọi cổng → hủy lần thử ở cổng, báo 409
    }
}
```

Bước ghi lỗi vì có người ghi chồng (`@Version`, unique constraint) thì `DataAccessException`: nếu bước mạng idempotent (cùng idempotency key cho ra cùng kết quả) thì thử lại bước ghi một lần là đủ.

### 3.5. Test service

Unit test, không Spring: mock port bằng Mockito, cố định giờ bằng `Clock.fixed`.

```java
class CreateProductServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-11T00:00:00Z"), ZoneOffset.UTC);

    private ProductRepositoryPort products;
    private CreateProductService service;

    @BeforeEach
    void setUp() {
        products = mock(ProductRepositoryPort.class);
        service = new CreateProductService(products, CLOCK);
    }

    @Test
    void execute_savesDraft() {
        when(products.existsBySlug("mesa-classic")).thenReturn(false);
        when(products.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ProductView view =
                service.execute(new CreateProductCommand("Mesa Classic", ProductLine.HERITAGE, Gender.UNISEX, UUID.randomUUID()));

        assertThat(view.slug()).isEqualTo("mesa-classic");
        assertThat(view.status()).isEqualTo("DRAFT");
    }

    @Test
    void execute_slugTaken_isRejected() {
        when(products.existsBySlug("mesa-classic")).thenReturn(true);

        assertThatThrownBy(() -> service.execute(new CreateProductCommand("Mesa Classic", ProductLine.HERITAGE, Gender.UNISEX, UUID.randomUUID())))
                .isInstanceOf(ProductSlugTakenException.class);
        verify(products, never()).save(any());
    }
}
```

---

## 4. Tầng `infrastructure`

### 4.1. `AuditEntity` (common)

Tạo ở CAT-02 cùng dependency `spring-boot-starter-data-jpa`. Id **không** nằm ở đây vì domain tự sinh `UUID`, mỗi entity tự khai báo `@Id`.

```java
package com.strideshop.common.jpa.entity;

@Getter
@Setter
@MappedSuperclass
public abstract class AuditEntity {

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
```

### 4.2. JPA entity

```java
package com.strideshop.catalog.infrastructure.persistence.entity;

@Entity
@Table(name = "product", schema = "catalog")
@Getter
@Setter
@NoArgsConstructor
public class ProductJpaEntity extends AuditEntity {

    @Id
    private UUID id;                                   // gán từ domain, không @GeneratedValue

    @Version
    private Long version;                              // Long, không long: null = bản ghi mới → persist

    @Column(name = "slug", nullable = false)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ProductStatus status;                      // entity được dùng enum domain của chính module

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attributes", nullable = false)
    private Map<String, String> attributes = new LinkedHashMap<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<ColorwayJpaEntity> colorways = new ArrayList<>();
}
```

Quy tắc: tên cột viết rõ trong `@Column(name = …)`; `spring.jpa.hibernate.ddl-auto=validate` (schema do Flyway quản lý); không có logic trong entity. Bảng có `created_at`/`updated_at` thì kế thừa `AuditEntity`; chỉ tự khai báo hai cột đó khi **nghiệp vụ** đặt hoặc đọc giờ (ví dụ `Cart.updatedAt` cho job dọn giỏ), vì khi đó giờ phải từ `Clock`.

### 4.3. Spring Data repository

```java
package com.strideshop.catalog.infrastructure.persistence.repository;

public interface ProductJpaRepository extends JpaRepository<ProductJpaEntity, UUID> {

    Optional<ProductJpaEntity> findBySlug(String slug);

    boolean existsBySlug(String slug);
}
```

### 4.4. Persistence adapter

Adapter tự map hai chiều bằng method private. Không có class mapper riêng.

```java
package com.strideshop.catalog.infrastructure.adapter;

@Component
@RequiredArgsConstructor
public class ProductPersistenceAdapter implements ProductRepositoryPort {

    private final ProductJpaRepository products;

    @Override
    @Transactional                     // adapter tự mở transaction; service có transaction thì nhập chung
    public Product save(Product product) {
        ProductJpaEntity entity =
                products.findById(product.getId()).orElseGet(ProductJpaEntity::new);
        apply(product, entity);
        return toDomain(products.save(entity));
    }

    @Override
    @Transactional(readOnly = true)    // open-in-view tắt: phải đọc hết collection lazy trong transaction
    public Optional<Product> findById(UUID id) {
        return products.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)    // open-in-view tắt: phải đọc hết collection lazy trong transaction
    public Optional<Product> findBySlug(String slug) {
        return products.findBySlug(slug).map(this::toDomain);
    }

    @Override
    public boolean existsBySlug(String slug) {
        return products.existsBySlug(slug);
    }

    /** Domain → entity. Dòng con đồng bộ theo id: xoá dòng không còn, sửa tại chỗ, thêm dòng mới. */
    private void apply(Product product, ProductJpaEntity entity) {
        entity.setId(product.getId());
        entity.setSlug(product.getSlug());
        entity.setStatus(product.getStatus());
        entity.setAttributes(product.getAttributes());
        Set<UUID> wanted = product.getColorways().stream().map(Colorway::getId).collect(toSet());
        entity.getColorways().removeIf(row -> !wanted.contains(row.getId()));   // orphanRemoval → DELETE
        Map<UUID, ColorwayJpaEntity> rows =
                entity.getColorways().stream().collect(toMap(ColorwayJpaEntity::getId, row -> row));
        for (Colorway colorway : product.getColorways()) {
            ColorwayJpaEntity row = rows.get(colorway.getId());
            if (row == null) {                                                  // mới → INSERT
                row = new ColorwayJpaEntity();
                row.setProduct(entity);
                entity.getColorways().add(row);
            }
            // ... set từng field; giá trị không đổi thì Hibernate không UPDATE
        }
    }
    // Không dùng entity.getColorways().clear() rồi thêm lại: Hibernate sẽ DELETE + INSERT mọi dòng con.

    /** Entity → domain: luôn qua builder (rehydrate), không qua factory. */
    private Product toDomain(ProductJpaEntity entity) {
        return Product.builder()
                .id(entity.getId())
                .slug(entity.getSlug())
                .status(entity.getStatus())
                .attributes(entity.getAttributes())
                .colorways(entity.getColorways().stream().map(this::toDomain).toList())
                .build();
    }
}
```

### 4.5. JDBC read adapter

Truy vấn đọc phức tạp dùng SQL viết tay bằng `JdbcClient` và trả thẳng View. **Không ghi** qua adapter đọc. Với các trường hợp ghi SQL ở [14 §5.5](14-backend-structure-conventions.md#55-persistence), dùng port ghi riêng. Ví dụ [WishlistJdbcAdapter](../backend/src/main/java/com/strideshop/cart/infrastructure/adapter/WishlistJdbcAdapter.java) triển khai `WishlistRepositoryPort`. `load` dựng aggregate, `insert` và `delete` chỉ ghi phần thay đổi của từng tài khoản trong transaction của service. Không ánh xạ thêm entity JPA cho bảng này.

```java
package com.strideshop.catalog.infrastructure.adapter;

@Component
@RequiredArgsConstructor
public class ProductListingJdbcAdapter implements ProductListingReadPort {

    private static final String FIND_PUBLISHED =
            """
            SELECT p.slug, p.name, c.code AS colorway_code, c.list_price, c.sale_price, c.currency
            FROM catalog.product p
            JOIN catalog.colorway c ON c.product_id = p.id
            WHERE p.status = 'PUBLISHED'
            ORDER BY p.released_at DESC, c.sort_order
            LIMIT :limit
            """;

    private final JdbcClient jdbc;

    @Override
    public List<ProductCardView> findPublished(int limit) {
        return jdbc.sql(FIND_PUBLISHED).param("limit", limit).query(ProductCardView.class).list();
    }
}
```

### 4.6. Controller và request

```java
package com.strideshop.catalog.infrastructure.restapi.uidto;

/** Body HTTP: kiểm tra định dạng bằng Bean Validation, quy tắc nghiệp vụ để domain kiểm. */
public record CreateProductRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull ProductLine line,
        @NotNull Gender gender,
        @NotNull UUID categoryId) {

    public CreateProductCommand toCommand() {
        return new CreateProductCommand(name, line, gender, categoryId);
    }
}
```

```java
package com.strideshop.catalog.infrastructure.restapi;

@RestController
@RequiredArgsConstructor
public class ProductController {

    private final ProductQueryUseCase productQuery;      // controller phụ thuộc interface use case
    private final CreateProductUseCase createProduct;

    @GetMapping("/api/v1/admin/products/{id}")
    public ResponseEntity<UIApiResponse<ProductResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(UIApiResponse.of(ProductResponse.from(productQuery.getById(id))));
    }

    @GetMapping("/api/v1/admin/products")
    public ResponseEntity<UIPageResponse<ProductResponse>> list(
            @RequestParam(defaultValue = "1") int page,          // đếm từ 1
            @RequestParam(defaultValue = "20") int pageSize) {
        UIPageRequestInput pr = UIPageRequestInput.of(page, pageSize);   // → đếm từ 0, kẹp trần
        Page<ProductView> found = productQuery.list(pr.getPage(), pr.getSize());
        return ResponseEntity.ok(
                UIPageResponse.from(
                        found.getContent().stream().map(ProductResponse::from).toList(), found));
    }

    @PostMapping("/api/v1/admin/products")
    public ResponseEntity<UIApiResponse<ProductResponse>> create(
            @Valid @RequestBody CreateProductRequest request) {
        ProductView view = createProduct.execute(request.toCommand());
        return ResponseEntity.created(URI.create("/api/v1/admin/products/" + view.id()))
                .body(UIApiResponse.of(ProductResponse.from(view)));
    }
}
```

```java
package com.strideshop.catalog.infrastructure.restapi.uidto.response;

/** JSON trả ra; đổi tên field ở View không làm đổi API. */
public record ProductResponse(UUID id, String name, String status) {

    public static ProductResponse from(ProductView view) {
        return new ProductResponse(view.id(), view.name(), view.status());
    }
}
```

Controller luôn trả `ResponseEntity`; đối tượng đơn bọc `UIApiResponse { data }`, danh sách phân trang bọc `UIPageResponse` (phẳng, `number` đếm từ 1), cả hai ở `common/web/response`. Use case danh sách trả `Page<…View>` của Spring Data; adapter JDBC tự dựng `PageImpl`. Đã có: [`UIApiResponse`](../backend/src/main/java/com/strideshop/common/web/response/UIApiResponse.java), [`UIPageResponse`](../backend/src/main/java/com/strideshop/common/web/response/UIPageResponse.java), [`UIPageRequestInput`](../backend/src/main/java/com/strideshop/common/web/request/UIPageRequestInput.java).

### 4.7. `GlobalExceptionHandler` (common)

✅ Đã có: [`GlobalExceptionHandler`](../backend/src/main/java/com/strideshop/common/web/GlobalExceptionHandler.java). Module **không** viết handler riêng: exception nghiệp vụ mới chỉ cần kế thừa đúng nhánh (bảy nhánh 400, 401, 403, 404, 409, 422, 503 ở [14 §3](14-backend-structure-conventions.md#3-common--dùng-chung-giữ-nhỏ)), handler tự đổi thành problem+json có `code`, `requestId` (bảng ở [06 §3](06-api-design.md#3-định-dạng-lỗi)).

### 4.8. Publish và nghe domain event

✅ Đã có (ORD-06, TD-10): [`DomainEventPublisher`](../backend/src/main/java/com/strideshop/common/domain/event/DomainEventPublisher.java) ở `common/domain/event`, adapter [`SpringDomainEventPublisher`](../backend/src/main/java/com/strideshop/common/messaging/event/SpringDomainEventPublisher.java) ở `common/messaging/event` phát cho listener đồng bộ và ghi vào outbox (EVT-01, [ADR-0014](adr/0014-transactional-outbox.md)).

```java
// common/domain/event/DomainEventPublisher.java
public interface DomainEventPublisher {

    void publish(DomainEvent event);

    default void publishAll(Collection<? extends DomainEvent> events) {
        events.forEach(this::publish);
    }
}
```

Service phát **sau khi lưu**, trong transaction đang chạy, và lấy event từ đối tượng đã gọi method nghiệp vụ (bản `save` trả về là đối tượng dựng lại từ DB, không mang event):

```java
order.markPaid(providerRef, now);
orders.save(order);
events.publishAll(order.pullDomainEvents());
```

Chỉ **phản ứng phụ** đi qua event: việc không ai đứng chờ, như email, đếm số đã bán, sau này điểm thành viên. Câu hỏi để phân loại ([ADR-0016](adr/0016-cart-leaves-at-order.md)): *ngay sau khi bấm, khách có nhìn thấy kết quả của việc này không?* Có thì gọi thẳng use case trong cùng transaction: giữ hàng, trừ kho, **trừ hàng đã đặt khỏi giỏ**, đưa hàng của đơn chưa trả về giỏ (TD-10, REV-07).

Bên nhận nằm trong `infrastructure/event`, là một bean `EventConsumer` làm đúng một việc. Nghe event của module khác thì chỉ được import `<module>.domain.event`, không `domain.model` (ArchUnit). Nếu module nghe đang được module phát gọi tới, đặt bên nhận ở **module phát** để không phụ thuộc vòng — như [`SalesCountConsumer`](../backend/src/main/java/com/strideshop/ordering/infrastructure/event/SalesCountConsumer.java) (`ordering` đã gọi `catalog.application`):

```java
package com.strideshop.ordering.infrastructure.event;

@Component
@RequiredArgsConstructor
public class SalesCountConsumer implements EventConsumer {

    private final RecordSalesUseCase sales;

    @Override
    public String name() {
        return "sales-count"; // nằm trong DB và là tên queue: đổi tên là thành bên nhận mới
    }

    @Override
    public void subscribe(EventSubscriptions on) {
        on.event(OrderPaidEvent.class, this::onPaid);
    }

    void onPaid(OrderPaidEvent event) {
        sales.sold(event.quantities());
    }
}
```

**Bỏ một bên nhận**: thêm tên của nó vào `RetiredQueues.CONSUMERS`. Queue và binding trên RabbitMQ là bền, code không khai báo nữa thì chúng vẫn còn và tiếp tục nhận tin không ai đọc; `RetiredQueues` xóa chúng mỗi lần nối broker. Tên trong danh sách đó không được dùng lại.

**Đổi một sự kiện**: chỉ được **thêm** trường. Tin cũ còn trong queue, phòng chờ, queue lỗi lúc deploy sẽ được đọc vào record của bản mới; bỏ hay đổi tên trường thì chúng đọc ra `null`. Muốn đổi nghĩa thì làm loại sự kiện mới, giữ bên nhận loại cũ thêm một bản phát hành (REV-07, A-3).

Không viết `@RabbitListener`, `@Transactional` hay đoạn chống trùng: phần dùng chung đã tạo queue, mở transaction, ghi dấu và gọi lại khi lỗi ([ADR-0015](adr/0015-rabbitmq-after-outbox.md)). Use case được gọi phải **tham gia** transaction đó; mở `REQUIRES_NEW` thì việc và dấu chống trùng không còn cùng commit.

Bên nhận chỉ làm việc **ngoài DB** (gửi email, `notification/infrastructure/event/OrderEmailConsumer`) thì thêm `worksOutsideDatabase()` trả `true`. Phần dùng chung khi đó không mở transaction: xem dấu, làm việc, xong mới ghi dấu. Lỗi giữa "làm xong" và "ghi dấu" thì làm lại một lần (D-4); vì vậy chỉ dùng cho việc lặp lại được, và use case không ghi DB:

```java
@Override
public boolean worksOutsideDatabase() {
    return true; // gửi SMTP: không giữ kết nối DB trong lúc chờ máy chủ mail
}
```

Khi phản ứng **phải** commit cùng việc chính (thanh toán thành công thì đơn `PAID` và trừ kho, không được có thanh toán `PAID` mà đơn vẫn chờ), dùng listener **đồng bộ**: chạy ngay trong `publishAll`, cùng transaction của bên phát; lỗi thì cả hai rollback. Use case nó gọi đòi transaction có sẵn (`MANDATORY`) để không lỡ chạy riêng ([ADR-0012](adr/0012-payment-module.md)):

```java
@Component
@RequiredArgsConstructor
public class PaymentEventsListener {

    private final MarkOrderPaidUseCase markOrderPaid;   // @Transactional(propagation = MANDATORY)

    @EventListener                                      // không AFTER_COMMIT
    public void onSucceeded(PaymentSucceededEvent event) {
        markOrderPaid.markPaid(event.orderId(), event.providerRef());
    }
}
```

Chỉ dùng cách này cho lệnh phải thành công cùng nhau; phản ứng phụ vẫn qua outbox.

---

## 5. Test tầng infrastructure

### 5.1. IT cho adapter

PostgreSQL thật qua Testcontainers, dùng chung một context: đánh dấu `@IntegrationTest`, rollback sau mỗi test bằng `@Transactional`.

```java
@IntegrationTest
@Transactional
class ProductPersistenceAdapterIT {

    @Autowired ProductPersistenceAdapter adapter;
    @Autowired JdbcClient jdbc;

    @Test
    void save_thenFindBySlug_returnsSameProduct() {
        Product product = Product.draft("Mesa Classic", ProductLine.HERITAGE, Gender.UNISEX, existingCategoryId());
        product.addColorway("TC75806", "White", Set.of("white"), Money.ofMinor(2_500_000, Currency.getInstance("VND")));

        adapter.save(product);

        assertThat(adapter.findBySlug("mesa-classic"))
                .get()
                .usingRecursiveComparison()
                .ignoringFields("domainEvents")
                .isEqualTo(product);
    }
}
```

### 5.2. Test controller

Chỉ dựng tầng web (`@WebMvcTest`), mock use case. Package của Boot 4: `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`.

```java
@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired MockMvcTester mvc;
    @MockitoBean ProductQueryUseCase productQuery;
    @MockitoBean CreateProductUseCase createProduct;

    @Test
    void get_unknownId_returns404WithCode() {
        UUID id = UUID.randomUUID();
        when(productQuery.getById(id)).thenThrow(new ProductNotFoundException(id));

        assertThat(mvc.get().uri("/api/v1/admin/products/{id}", id))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("PRODUCT_NOT_FOUND");
    }
}
```

---

## 6. Lựa chọn riêng và lý do

| Chủ đề | Chọn | Lý do |
|---|---|---|
| Id | `UUID` do domain sinh | Bảng V1 dùng `uuid`; có id ngay khi tạo, khỏi chờ insert |
| `version` | Chỉ bảng gốc có cột `version` (V1) | Khóa lạc quan ở mức aggregate |
| Response lỗi | `ProblemDetail` + `code` | Chuẩn RFC 9457, Spring hỗ trợ sẵn ([06 §3](06-api-design.md#3-định-dạng-lỗi)) |
| Port ghi trả về | Domain (`save` trả `Product`), service đổi sang View | Service test đơn giản hơn; adapter không cần biết View |
| Mã lỗi | Exception có `code` ổn định | Frontend dựa vào `code` ([06](06-api-design.md)) |
| Domain event mang | Chỉ kiểu thường (UUID, String…) | Để module khác nghe mà không import `domain.model` |
| Interface use case | Mỗi interface tự khai báo method | Interface chung không nơi nào gọi qua; phần lớn use case có tên method riêng (REV-04) |
| `@Transactional` ở adapter | `save` và method đọc có collection lazy | Có service cố ý không mở transaction (gọi Stripe, băm mật khẩu), adapter phải tự lo |
| Access token | Tự cấp và tự kiểm (`AccessTokenPort`, Spring Security resource server) | Không có gateway đăng nhập đứng trước ([ADR-0003](adr/0003-auth-jwt-refresh-cookie.md)) |
| Thiếu khóa kiểm chữ ký | Không khởi động | Bỏ qua chữ ký là ai cũng tự làm token được |
| Lọc danh sách | Tham số query rõ ràng + `JdbcClient` | API công khai ([06 §2](06-api-design.md#2-phân-trang-lọc-sắp-xếp)), không cần ngôn ngữ lọc tự do |
