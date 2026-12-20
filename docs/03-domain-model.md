# 03 — Mô hình nghiệp vụ (Domain Model, DDD)

| | |
|---|---|
| **Đọc trước** | [G0.03 Value object, entity](file:///D:/LearningSE/Lessons/gd0-nen-tang/03-value-object-entity.md), [G3.09 DDD](file:///D:/LearningSE/Lessons/gd3-thiet-ke/09-ddd.md), [G3.05 Pattern hành vi (State, Strategy)](file:///D:/LearningSE/Lessons/gd3-thiet-ke/05-pattern-behavioral.md) |
| **Dùng cho** | Chia module backend ([04](04-architecture.md)), thiết kế bảng ([05](05-database-design.md)) |

## 1. Subdomain, bounded context, context map

Xác định theo DDD chiến lược, ba bước ([ADR-0011](adr/0011-bounded-contexts.md)):

1. **Subdomain** (không gian bài toán): doanh nghiệp làm những mảng việc gì.
2. **Bounded context** (không gian giải pháp): vùng mà một thuật ngữ giữ một nghĩa, một bộ quy tắc. Phép thử: cùng một từ mang nghĩa khác nhau thì là hai context.
3. **Context map**: các context quan hệ với nhau thế nào.

Mỗi bounded context là **một module** trong modular monolith (và là ứng viên tách service sau này). Không phải module nào cũng là bounded context (§1.3).

### 1.1. Subdomain

| Subdomain | Loại | Vì sao |
|---|---|---|
| Giữ hàng và bán hàng giới hạn (Inventory, Drop) | **Core** | Giày bán theo đợt, tranh mua công bằng, không bán quá số có: chỗ khó và tạo khác biệt |
| Đặt hàng (Ordering) | **Core** | Vòng đời đơn, nhất quán với kho và tiền |
| Giá và khuyến mãi | Core | Quy tắc giảm giá, mã, thứ tự áp dụng |
| Danh mục sản phẩm | Supporting | Cần nhưng không đặc thù |
| Mua sắm trước khi đặt (giỏ, wishlist) | Supporting | |
| Thanh toán | Supporting | Trừ tiền do cổng làm (generic); phần của mình là lần thử trả, hoàn tiền, đối soát |
| Giao vận | Supporting | Gửi hàng qua đơn vị vận chuyển, theo dõi, nhận hàng trả |
| Khách hàng, Đánh giá, Khách hàng thân thiết | Supporting | |
| Định danh và phân quyền | **Generic** | Mọi hệ thống đều có; làm theo chuẩn (JWT, OAuth) |
| Thông báo, Tìm kiếm | Generic | Năng lực kỹ thuật |

Core/supporting/generic là phán đoán chiến lược cho StrideShop: core là nơi quy tắc khó nhất, đáng đầu tư thiết kế và test nhất.

### 1.2. Bounded context

| Từ | Nghĩa ở từng nơi |
|---|---|
| "Sản phẩm" | Catalog: tên, mô tả, ảnh, màu. Inventory: SKU và số lượng. Ordering: dòng hàng chụp giá lúc mua. Fulfillment: kiện hàng |
| "Người dùng" | Identity: tài khoản, mật khẩu, vai trò. Customer: người mua, địa chỉ. Ordering: người đặt (id + email) |
| "Hủy" | Ordering: đơn `CANCELLED`. Payment: hủy lần thử trả, hoặc hoàn tiền. Inventory: nhả hàng hoặc nhập lại kho |

| Bounded context | Module | Ngôn ngữ | Quy tắc riêng | Mốc |
|---|---|---|---|---|
| **Catalog** | `catalog` | Product, Colorway, SKU | Giá sale < giá gốc, luật publish | ✅ M1 |
| **Pricing & Promotion** | `pricing` | PriceBreakdown, PricingRule, PromoCode | Thứ tự áp dụng, tổng không âm | ✅ M0 |
| **Inventory** | `inventory` | StockItem, Reservation, Movement | Không bán quá số có; mọi biến động có lý do; kiểm kê, đối soát kho | ✅ M1 |
| **Shopping** | `cart` | Cart, CartLine, Wishlist | Giới hạn số lượng, gộp giỏ và danh sách yêu thích khi đăng nhập | ✅ M2, M6 |
| **Ordering** | `ordering` | Order, OrderStatus, StatusChange | State machine, chụp giá lúc mua, hết hạn, thay đơn | ✅ M3 |
| **Payment** | `payment` | Payment, PaymentAttempt, Refund | Một đơn nhiều lần thử, tối đa một lần thành công; mỗi lần hoàn tối đa một lần; đối soát giao dịch | ✅ M3 (ARCH-01) |
| **Identity & Access** | `identity` | Account, Role, Session, PasswordReset | Mật khẩu, khóa tài khoản, quyền `CUSTOMER`/`STAFF`/`ADMIN` | ✅ M4 (khóa tài khoản: M7) |
| **Customer** | `customer` | AddressBook, Address | Luôn có một địa chỉ mặc định, tối đa một số địa chỉ | ✅ M4 (CUS-01); hồ sơ khách (CustomerProfile) khi có tính năng cần |
| **Fulfillment** | `fulfillment` | Shipment, Carrier, Tracking | Giao, giao lỗi, nhận hàng trả | Khi tích hợp GHN (TD-13) |
| **Review** | `review` | Review, Rating, Moderation | Chỉ người đã nhận hàng; một review mỗi sản phẩm; phải duyệt | M6b |
| **Loyalty** | `loyalty` | Points, Tier | Cộng/trừ điểm, lên hạng | M8 |
| **Drop** | `drop` | Release, Entry, Allocation | Hàng chờ, phân suất công bằng | M8 |

- **Wishlist** không phải context riêng: cùng ngôn ngữ "đồ khách giữ lại trước khi mua" với giỏ, là một aggregate trong Shopping. Package giữ tên `cart`.
- **Customer** và **Identity** là hai context: Identity áp dụng cho mọi người dùng kể cả staff; Customer chỉ là người mua, hiện chỉ có sổ địa chỉ. Đơn, giỏ tham chiếu người dùng bằng id tài khoản của Identity.
- **Fulfillment** tới M5 là các trạng thái `PROCESSING`/`SHIPPED`/`DELIVERED` trong `Order` (TD-13); tách khi tích hợp đơn vị vận chuyển.

### 1.3. Không phải bounded context

| Thứ | Là gì | Ở đâu |
|---|---|---|
| Admin / Staff | Người dùng có vai trò `STAFF`/`ADMIN` trong Identity | Không có module `admin`. Use case của staff nằm trong context sở hữu nghiệp vụ; controller ở `restapi` của module đó, tiền tố `/api/v1/admin/**` (ví dụ `AdminOrderController` trong `ordering`) |
| `search` | Read model của Catalog + Inventory ([ADR-0008](adr/0008-search-read-model.md)) | Module kỹ thuật |
| `notification` | Năng lực gửi email/thông báo (generic) | Module kỹ thuật (M6) |
| `common` | Shared kernel: `Money`, `Email`, lỗi, phân trang, job | Dùng chung |
| `devseed` | Công cụ sinh dữ liệu dev | |
| Stripe, MoMo, GHN, Google | Hệ thống bên ngoài | Sau adapter (anticorruption layer) của Payment, Fulfillment, Identity |

### 1.4. Context map

```mermaid
flowchart LR
  IDN[Identity & Access]
  CAT[Catalog]
  PRO[Pricing & Promotion]
  INV[Inventory]
  SHOP[Shopping]
  ORD[Ordering]
  PAY[Payment]
  FUL[Fulfillment]
  SRCH[[search - read model]]
  NOTI[[notification]]
  REV[Review]
  LOY[Loyalty]
  STRIPE{{Stripe / MoMo}}
  GHN{{GHN}}
  SHOP -->|đọc SKU, giá| CAT
  SHOP -->|tính giá| PRO
  ORD -->|snapshot giỏ, trừ hàng đã đặt| SHOP
  ORD -->|tính giá| PRO
  ORD -->|cộng / trừ số bán| CAT
  ORD -->|giữ / nhả / trừ hàng| INV
  ORD -->|mở, bắt đầu, chốt, đóng thanh toán| PAY
  PAY -.PaymentSucceeded.-> ORD
  PAY -->|ACL| STRIPE
  ORD -.OrderPaid / Cancelled.-> FUL
  FUL -->|ACL| GHN
  ORD -.OrderDelivered.-> REV
  ORD -.OrderPaid.-> LOY
  ORD -.Order events.-> NOTI
  SRCH -->|đọc bảng bằng SQL| CAT
  SRCH -->|đọc bảng bằng SQL| INV
  IDN -->|accountId| ORD
  IDN -->|accountId| SHOP
```

Mũi tên liền: gọi đồng bộ qua `application` (bên gọi là downstream, customer–supplier). Mũi tên đứt: domain event. ACL: adapter dịch ngôn ngữ của hệ thống ngoài sang ngôn ngữ của context. `common` là shared kernel. Fulfillment, Review, Loyalty, `notification` chưa có code: mũi tên của chúng là thiết kế đích. `search` đọc thẳng bảng của Catalog và Inventory ([ADR-0008](adr/0008-search-read-model.md)), không nghe event.

**Quy tắc giao tiếp giữa context**
1. Gọi đồng bộ **chỉ qua tầng `application`** của module kia: interface use case ở `application/port/driving` và DTO ở `application/dto` (ví dụ `ordering` gọi `inventory` `ReserveStockUseCase`, nhận `ReservationView`). Không import `domain` hay `infrastructure` của module khác, kể cả repository/entity. Không có package `api` riêng ([ADR-0007](adr/0007-lean-hexagonal-style.md)), `ArchitectureTest` kiểm tra.
2. Phản ứng phụ không ai đứng chờ (gửi mail, đếm số đã bán, cộng điểm, cập nhật search index) đi qua **domain event**. Việc khách thấy kết quả ngay sau khi bấm thì gọi thẳng use case trong cùng transaction, như trừ hàng đã đặt khỏi giỏ ([ADR-0016](adr/0016-cart-leaves-at-order.md)): listener ở `infrastructure` của module nghe, chỉ được import `domain.event` của module phát (`ArchitectureTest`). Module không được phụ thuộc vòng (`modules_have_no_dependency_cycles`): nếu module phát đã gọi `application` của module kia (ordering → catalog), listener đặt ở module phát và gọi use case của module kia (TD-10). Event được ghi vào **outbox** cùng transaction với thay đổi gây ra nó, rồi giao cho từng bên nhận (`EventConsumer`) **sau commit**, ít nhất một lần ([ADR-0014](adr/0014-transactional-outbox.md)): bên nhận lỗi không làm hỏng giao dịch gốc, app chết cũng không mất việc. Từ outbox tới bên nhận đi qua RabbitMQ, mỗi bên nhận một queue ([ADR-0015](adr/0015-rabbitmq-after-outbox.md)). Lệnh phải thành công cùng giao dịch (giữ hàng, trừ kho) thì gọi trực tiếp theo luật 1, không qua event.
3. Ngoại lệ có chủ đích: module upstream cần module downstream đổi trạng thái **trong cùng transaction** thì phát event và downstream nghe **đồng bộ** (`@EventListener`, không `AFTER_COMMIT`). Hiện chỉ có một chỗ: `PaymentSucceededEvent` → `ordering` đánh dấu đơn `PAID` và trừ kho cùng commit với `Payment` `PAID` ([ADR-0012](adr/0012-payment-module.md)). `payment` không gọi ngược `ordering`.
4. Context không dùng chung bảng. Tham chiếu chéo chỉ bằng **ID** (ví dụ Order lưu `skuId`, không lưu object `Sku`; `Payment` lưu `orderId`).

## 2. Aggregate, Entity, Value Object

### 2.1. Catalog

```mermaid
classDiagram
  class Product {
    <<Aggregate Root>>
    UUID id
    String slug
    String name
    ProductLine line
    UUID categoryId
    Gender gender
    Map~String,String~ attributes
    boolean promotionExcluded
    ProductStatus status
    Instant releasedAt
    +draft(...)$ Product
    +addColorway(...) Colorway
    +edit(details)
    +editColorway(id, details, hidden)
    +addSku(colorwayId, size) Sku
    +changeSkuVisibility(skuId, hidden)
    +publish(now)
    +archive()
    +excludeFromPromotions()
    +badgesOf(colorway, now) Set~Badge~
  }
  class Colorway {
    <<Entity>>
    String code
    String colorName
    Set~String~ colorFamilies
    Money listPrice
    Money salePrice
    List~String~ images
    Set~Badge~ badges
    +changePrice(list, sale)
    +addSku(size) Sku
    +discountPercent() OptionalInt
  }
  class Sku {
    <<Entity>>
    UUID id
    String code
    Size size
  }
  class Money {
    <<Value Object>>
    long amountMinor
    Currency currency
  }
  Product "1" *-- "1..*" Colorway
  Colorway "1" *-- "1..*" Sku
  Colorway ..> Money
```

**Bất biến (invariants)**
- `salePrice` nếu có thì `0 < salePrice < listPrice`.
- Mã Colorway và SKU duy nhất toàn hệ thống.
- Product chỉ `publish()` được khi có ≥ 1 Colorway đang hiện, và mọi Colorway đang hiện đều có ≥ 1 ảnh và ≥ 1 SKU đang hiện (ADM-01).
- Không xóa Product, Colorway, SKU: Product thì `archive()`, Colorway và SKU thì ẩn (`hidden`). Product đang bán thì Colorway mới thêm bắt đầu ở trạng thái ẩn, và chỉ hiện được khi đủ ảnh và SKU.
- `slug`, mã Colorway, nhãn size không đổi sau khi tạo.

> Vì sao Colorway là entity con chứ không phải aggregate riêng? Vì thay đổi Colorway (giá, ảnh) luôn đi trong ngữ cảnh Product và số lượng nhỏ (≤ ~40 màu). Nếu sau này cập nhật giá theo lô gây tranh chấp khóa, cân nhắc tách — ghi lại bằng ADR.

### 2.2. Inventory

```mermaid
classDiagram
  class StockItem {
    <<Aggregate Root>>
    UUID skuId
    int onHand
    int reserved
    +available() int
    +coverage(quantity) StockCoverage
  }
  class ColorwayStock {
    <<Domain Service>>
    +levels(skuIds, stock) Map~UUID, StockLevel~
  }
  class Reservation {
    <<Aggregate Root>>
    UUID id
    UUID orderId
    List~ReservationLine~ lines
    Instant createdAt
    Instant expiresAt
    ReservationStatus status
  }
```

- Mọi id là `UUID` (không bọc thành `OrderId`, `SkuId`… — [ADR-0007](adr/0007-lean-hexagonal-style.md)); inventory chỉ giữ `orderId` của ordering, không phụ thuộc kiểu của module đó.
- Giữ, bán, nhả, nhập và chỉnh kho **không** làm trên object `StockItem`: nhiều người đổi một SKU cùng lúc nên phải là UPDATE có điều kiện ở DB ([ADR-0005](adr/0005-inventory-reservation.md)). `StockItem` chỉ để đọc mức tồn. Một lần admin chỉnh kho là `StockAdjustment` (thay đổi bao nhiêu, vì sao), áp dụng ở `StockAdjustmentJdbcAdapter` (ADM-03). `Reservation.getLines()` luôn gộp theo SKU và theo thứ tự UUID của PostgreSQL, nên mọi transaction đi theo nó đều khóa cùng một thứ tự, không deadlock. (Bản M0 có `StockReserver` giữ hàng trong bộ nhớ; bỏ ở REV-04 vì không nơi nào dùng.)
- `Reservation` kết thúc đúng một lần: `ACTIVE → COMMITTED` (trả tiền, hoặc COD lúc đặt) hoặc `ACTIVE → RELEASED` (hết hạn, bị thay, hủy khi chưa trả). Hàng đã bán mà đơn bị hủy thì `COMMITTED → RETURNED` (`returnToStock`, ORD-09, M4 plan D-9): `on_hand` cộng lại, sổ kho ghi `RESTOCK`. Gọi lần hai gặp `RETURNED` → 409 `RESERVATION_NOT_COMMITTED`, nên kho không bị cộng đôi.
- "Sắp hết hàng" (FR-CAT-06, CAT-09) là mức của **cả phối màu**, không của từng cỡ: `ColorwayStock.levels` nhận các cỡ khách thấy (đã bỏ cỡ ẩn) và tồn của chúng; còn dưới 5 cỡ hoặc dưới 10 đôi khả dụng thì mọi cỡ còn hàng là `LOW`. Cỡ không có dòng tồn kho là `OUT`. Bản trước (DOM-03) đặt ngưỡng theo từng cỡ ở `StockItem.level`; bỏ ở rà soát sau M6 vì không còn ai dùng.
- `version` (optimistic locking) thuộc tầng persistence; lý do mỗi lần thay đổi nằm ở sổ `inventory_movement`.

**Bất biến cốt lõi (NFR-CONS-01)**: `0 ≤ reserved ≤ onHand`, tức `available = onHand − reserved ≥ 0`.

| Thao tác | onHand | reserved | Khi nào |
|---|---|---|---|
| `reserve(q)` | — | +q | Bấm "Đặt hàng" (FR-CHK-02) |
| `release(q)` | — | −q | Hết hạn / hủy trước khi trả tiền (kể cả `SUPERSEDED`, BD-09) |
| `commit(q)` | −q | −q | Thanh toán thành công; đơn COD ngay khi đặt |
| `restock(q)` | +q | — | Hủy đơn đã trừ kho, hàng trả về kho (BD-17) / nhập kho |

### 2.3. Shopping (module `cart`)

- `Cart` (aggregate root): `cartId`, `customerId?`, `lines: List<CartLine>`, `updatedAt`.
- `CartLine` (value object): `skuId`, `quantity (1..5)`.
- Cart **không** lưu giá — giá luôn được tính lại khi đọc (tránh giá cũ).
- `Wishlist` (WISH-01) là aggregate thứ hai trong Shopping ([ADR-0011](adr/0011-bounded-contexts.md)). Mỗi tài khoản giữ một tập mã phối màu. Gộp lấy hợp hai tập, giữ nguyên các mã đã lưu kể cả khi ngừng bán. Size và số lượng chỉ được chọn khi mua.

### 2.4. Ordering

```mermaid
classDiagram
  class Order {
    <<Aggregate Root>>
    UUID id
    OrderNumber number
    UUID customerId
    UUID cartId
    Long cartVersion
    Email email
    ShippingAddress shippingAddress
    List~OrderLine~ lines
    OrderCharges charges
    OrderStatus status
    PaymentMethod paymentMethod
    List~StatusChange~ history
    boolean refundRequired
    +place(number, customerId, cartId, cartVersion, email, address, lines, charges, method, now)$ Order
    +markPaid(paymentRef, now)
    +expire(now)
    +cancelByCustomer(now)
    +cancel(reason, by, now)
    +startProcessing(staffId, now)
    +ship(trackingNo, staffId, now)
    +deliver(staffId, now)
    +requestReturn(reason, now)
    +markReturned(now)
    +pullDomainEvents() List~DomainEvent~
  }
  class OrderLine {
    <<Value Object>>
    UUID skuId
    String productName
    String colorName
    String sizeLabel
    String imageUrl
    Money unitPrice
    int quantity
  }
  class OrderCharges {
    <<Value Object>>
    Money subtotal
    Money discount
    Money shippingFee
    Money total
  }
  Order "1" *-- "1..*" OrderLine
  Order *-- OrderCharges
```

- `customerId` = `null` với đơn của guest (BD-02).
- `cartId`: giỏ đã đặt ra đơn. Đơn chưa từng trả mà kết thúc thì hàng về lại giỏ này (REV-07). Đơn không giữ phiên bản giỏ nữa ([ADR-0016](adr/0016-cart-leaves-at-order.md)): đặt đơn trừ hàng khỏi giỏ trong cùng transaction, nên chính khóa lạc quan của giỏ chặn hai tab đặt cùng một giỏ.
- `OrderCharges` do module pricing tính rồi truyền vào; `Order` chỉ kiểm tra `subtotal = Σ dòng` và `total = subtotal − discount + shippingFee`. Ordering không import pricing.
- `refundRequired` bật khi hủy hoặc nhận lại hàng của đơn **đã thu tiền**: hủy thì bật khi đơn có `paymentRef` (đã trả qua cổng), nhận lại hàng (`markReturned`) thì luôn bật vì hàng đã giao là tiền đã thu, kể cả COD. Hủy đơn COD trước khi giao xong không phải hoàn gì (BD-16).

`OrderLine` là **snapshot** (FR-ORD-02): copy tên, màu, size, giá lúc mua.

### 2.5. Payment

```mermaid
classDiagram
  class Payment {
    <<Aggregate Root>>
    UUID id
    UUID orderId
    String orderNumber
    Money amount
    PaymentStatus status
    String paidRef
    Instant refundRequestedAt
    List~PaymentAttempt~ attempts
    +open(orderId, orderNumber, amount, now)$ Payment
    +recordAttempt(provider, providerRef, now) PaymentAttempt
    +attemptCanceled(providerRef, now)
    +confirm(providerRef, now) Confirmation
    +canClose() boolean
    +close(now)
    +requestRefund(now)
    +isRefundPending() boolean
    +refunded(providerRef, now)
  }
  class PaymentAttempt {
    <<Entity>>
    UUID id
    PaymentProvider provider
    String providerRef
    AttemptStatus status
  }
  Payment "1" *-- "0..*" PaymentAttempt
```

- Một `Payment` cho mỗi đơn trả trực tuyến (thẻ; ví sau này), tạo **cùng transaction đặt đơn**. Đơn COD không có `Payment`.
- `PaymentAttempt`: một lần khách trả ở cổng (Stripe PaymentIntent; mã QR MoMo sau này). Thẻ bị từ chối thì khách thử lại trên cùng lần thử (BD-14); lần thử mới chỉ khi không còn lần nào `OPEN` (mã QR hết hạn, đổi cổng).
- Bất biến: tối đa một lần thử làm `Payment` `PAID` (`paidRef`); chỉ `close` khi không còn lần thử `OPEN` (BD-10); lần thử nào cũng được ghi, kể cả khi `Payment` đã hết nhận, để tiền lỡ về thì hoàn được (BD-11); mỗi lần thử hoàn tối đa một lần, luôn toàn bộ (BD-16).
- `confirm` trả `PAID` (vừa thành công, phát `PaymentSucceededEvent`), `ALREADY_CONFIRMED`, hoặc `REFUND_REQUIRED` (tiền về cho lần thử khi `Payment` đã hết nhận: phải hoàn).
- `requestRefund` (ORD-09): đơn đã trả bị hủy thì ghi `refundRequestedAt` trong transaction hủy đơn, chỉ khi `PAID`. Còn nợ hoàn (`isRefundPending`) khi vẫn `PAID` mà đã yêu cầu; cổng hoàn xong thì `refunded` → `REFUNDED`. Gọi cổng nằm ngoài aggregate, sau commit ([ADR-0013](adr/0013-refund-on-cancel.md)).
- Không biết gì về `Order`: chỉ giữ `orderId` và `orderNumber` (để ghi metadata ở cổng, log, đối soát).

### 2.6. Value Object dùng chung

| VO | Quy tắc |
|---|---|
| `Money` | Lưu `long amountMinor` (xu/cent/đồng), không dùng `double`. Cộng trừ chỉ khi cùng `Currency`. |
| `Email` | Chuẩn hóa lowercase, kiểm tra định dạng |
| Slug (`String`) | `[a-z0-9-]+`, sinh từ tên bằng `StringUtils.toSlug` (bỏ dấu tiếng Việt) |
| Mã colorway (`String`) | `[A-Z0-9]{4,12}`, kiểm tra khi `Product.addColorway` |
| `Size` | Nhãn hiển thị (`"40 2/3"`, `"M"`) + `sortOrder` số để sắp đúng thứ tự (39 < 40 < 40⅔). Hệ size (EU/US/UK) chưa mô hình hóa |
| `ShippingAddress` | Tên người nhận, SĐT (chuẩn hóa số VN), dòng địa chỉ, phường/quận/tỉnh; snapshot trong đơn |

## 3. Domain Event

Catalog và Inventory chưa phát event nào: `search` đọc thẳng bảng (ADR-0008) nên không có index phải cập nhật.

| Event | Phát bởi | Ai nghe | Tác dụng |
|---|---|---|---|
| `OrderPlacedEvent` (có `paymentMethod`) | Ordering | Qua outbox: `PurchasedItemsConsumer` gọi Cart, `OrderEmailConsumer` (Notification) gửi email, `SalesCountConsumer` gọi Catalog (chỉ COD) | Đơn **COD**: trừ hàng đã đặt khỏi giỏ, email "đã xác nhận" (BD-13, NOTI-01), cộng số bán của phối màu. Trừ kho COD gọi trực tiếp trong transaction đặt đơn (M3 D-12, TD-10), không qua event |
| `PaymentSucceededEvent` | Payment | Ordering (đồng bộ, cùng transaction) | Đơn `PAID`, trừ kho (commit reservation) cùng commit với `Payment` `PAID` ([ADR-0012](adr/0012-payment-module.md)) |
| `OrderPaidEvent` | Ordering | Như trên, cho đơn thẻ; Loyalty ⏳ M8 | Trừ hàng đã đặt khỏi giỏ, email xác nhận, cộng số bán (qua outbox) |
| `OrderShippedEvent` (có `trackingNo`) | Ordering | `OrderEmailConsumer` (qua outbox) | Email "đã gửi hàng" kèm mã vận đơn (NOTI-01) |
| `OrderCancelledEvent` (có `previousStatus`, `quantities`, `refundRequired`) | Ordering | `SalesCountConsumer` gọi Catalog, `OrderEmailConsumer` gửi email (qua outbox) | Đơn đã tính là bán (`wasSold()`: hủy từ trạng thái khác `PENDING_PAYMENT`) thì trừ lại số bán (REV-06) và báo khách, nói tiền sẽ được hoàn khi `refundRequired` (NOTI-01); đơn thẻ chưa trả bị hủy thì khách chưa nhận email nào nên không báo. Nhả hàng, nhập lại kho, ghi nợ hoàn tiền **không** đi qua event: phải thành công cùng việc hủy đơn nên `ordering` gọi thẳng `inventory.application` và `payment.application` trong transaction hủy (ORD-09, [ADR-0013](adr/0013-refund-on-cancel.md)), như trừ kho COD lúc đặt. `previousStatus = PENDING_PAYMENT` → release; `CONFIRMED_COD`/`PAID` (và `PROCESSING`/`SHIPPED` ở ORD-10, BD-17) → restock; `refundRequired` → hoàn tiền |
| `OrderDeliveredEvent` | Ordering | `OrderEmailConsumer` (qua outbox); Review ⏳ M6b, Loyalty ⏳ M8 | Email "đã giao" (NOTI-01); sau này mở quyền đánh giá, cộng điểm |
| `OrderReturnedEvent` | Ordering | Chưa ai nghe (RET-01 ⏳ M6b) | Nhập lại kho và ghi nợ hoàn tiền sẽ gọi thẳng trong transaction như hủy đơn; event để trừ số bán |
| ~~`ReservationExpiredEvent`~~ | — | — | Bỏ ở DISC-02: trước khi nhả hàng phải hỏi cổng thanh toán (BD-10), nên job hết hạn nằm ở **ordering** và gọi `inventory.application` để nhả, không chờ event từ inventory |

Event đặt tên ở **thì quá khứ**, mang ID + dữ liệu tối thiểu và `occurredAt`; `eventId` (UUID) để consumer xử lý idempotent được gán khi tạo event. Event là record `…Event` implements `DomainEvent` trong `<module>/domain/event`; aggregate gom bằng `registerEvent`, service lấy ra bằng `pullDomainEvents()` sau khi lưu rồi publish (xem [14 §5.2](14-backend-structure-conventions.md#52-domain)). Event có bên nhận đi qua **Transactional Outbox** để không mất; tên lớp và tên trường của event nằm trong DB nên đổi tên phải chờ outbox cạn ([ADR-0014](adr/0014-transactional-outbox.md), [G9.05](file:///D:/LearningSE/Lessons/gd9-system-design/05-pattern-phan-tan.md)).

## 4. State machine đơn hàng

```mermaid
stateDiagram-v2
  [*] --> PENDING_PAYMENT: placeOrder (reserve OK)
  PENDING_PAYMENT --> PAID: payment succeeded
  PENDING_PAYMENT --> EXPIRED: hold due + payment can no longer succeed (BD-10)
  PENDING_PAYMENT --> CANCELLED: member cancels / superseded (BD-09)
  PENDING_PAYMENT --> CONFIRMED_COD: COD chosen
  CONFIRMED_COD --> PROCESSING: staff picks
  PAID --> PROCESSING: staff picks
  PAID --> CANCELLED: member cancels (refund)
  CONFIRMED_COD --> CANCELLED: member cancels
  PROCESSING --> SHIPPED: handed to carrier
  PROCESSING --> CANCELLED: staff cancels (FR-ORD-09)
  SHIPPED --> DELIVERED: delivered
  SHIPPED --> CANCELLED: delivery failed, parcel back (FR-ORD-09)
  DELIVERED --> RETURN_REQUESTED: within 30 days
  RETURN_REQUESTED --> RETURNED: received (refund required)
  RETURN_REQUESTED --> DELIVERED: staff rejects return (M6b)
  EXPIRED --> [*]
  CANCELLED --> [*]
  RETURNED --> [*]
```

Cài đặt: enum `OrderStatus` giữ bảng chuyển hợp lệ, `canTransitionTo(next)` trả lời; mọi method đổi trạng thái của `Order` đi qua một cửa kiểm tra đó. Mọi chuyển trạng thái ghi vào bảng `order_status_history`, kèm tài khoản đã đổi (`StatusChange.by`: khách đặt hay hủy đơn, staff xử lý đơn; `null` khi là hệ thống hoặc guest, ORD-10). Khách chỉ tự hủy được đơn `PENDING_PAYMENT`, `PAID`, `CONFIRMED_COD` (`cancelByCustomer`); đơn `PROCESSING`, `SHIPPED` chỉ staff hủy (`cancel`), vì phải biết hàng đang ở đâu. Hủy thì `refundRequired` khi đơn đã thu tiền qua cổng (`paymentRef`); đơn COD chưa thu đồng nào, kể cả đã gửi đi.

> DISC-02 thêm `PROCESSING → CANCELLED`, `SHIPPED → CANCELLED` (FR-ORD-09) và `RETURN_REQUESTED → DELIVERED` (từ chối trả hàng). Hai chuyển đầu có trong code từ M4. `RETURN_REQUESTED → DELIVERED` **chưa có trong code**, làm cùng luồng trả hàng (RET-01, M6b).

### 4.1. Ai được chuyển trạng thái

| Chuyển | Ai | Mốc |
|---|---|---|
| `→ PENDING_PAYMENT` / `CONFIRMED_COD` | Khách (bấm Đặt hàng) | M3 |
| `PENDING_PAYMENT → PAID` | `PaymentSucceededEvent`: webhook cổng thanh toán, hoặc job hết hạn hỏi cổng thấy tiền đã thu (BD-10) | M3 |
| `PENDING_PAYMENT → EXPIRED` | Job hết hạn (BD-10) | M3 |
| `PENDING_PAYMENT → CANCELLED` | Hệ thống khi khách đặt đơn mới từ cùng giỏ (`SUPERSEDED`, BD-09, M3); member tự hủy (M4) | M3/M4 |
| `PAID`/`CONFIRMED_COD → CANCELLED` | Member (FR-ORD-06); guest qua staff (BD-15) | M4 |
| `→ PROCESSING → SHIPPED → DELIVERED` | Staff (FR-ORD-07) | M4 |
| `PROCESSING`/`SHIPPED → CANCELLED` | Staff (FR-ORD-09) | M4 |
| `DELIVERED → RETURN_REQUESTED` | Member (FR-ORD-10); domain đã có, chưa có API | ⏳ M6b |
| `RETURN_REQUESTED → RETURNED`/`DELIVERED` | Staff | ⏳ M6b |

### 4.2. Vòng đời thanh toán (`Payment`, `PaymentAttempt`)

```mermaid
stateDiagram-v2
  state Payment {
    [*] --> AWAITING: order placed (online)
    AWAITING --> PAID: an attempt succeeded
    AWAITING --> CLOSED: order expired / superseded, no attempt open (BD-09, BD-10)
    PAID --> REFUNDED: paid attempt refunded (M4 cancel, M6b return)
  }
  state PaymentAttempt {
    [*] --> OPEN: customer starts paying at a provider
    OPEN --> SUCCEEDED: provider took the money
    OPEN --> CANCELED: provider confirmed canceled / expired
    SUCCEEDED --> REFUNDED: refunded in full (BD-11, BD-16)
  }
```

- Sự kiện "thẻ bị từ chối" (`payment_intent.payment_failed`) **không** đổi trạng thái: khách thử lại trên cùng lần thử (BD-14); chỉ ghi log mã lỗi.
- Tiền về cho lần thử khi `Payment` đã `CLOSED` (đơn đã kết thúc): lần thử `SUCCEEDED` rồi được hoàn, `REFUNDED`; `Payment` vẫn `CLOSED`, đơn giữ nguyên (BD-11, [ADR-0010](adr/0010-late-payment.md)).
- Lịch sử: V8 (ORD-05) có `ordering.payment` một dòng mỗi đơn (`PENDING | SUCCEEDED | CANCELED | REFUNDED`); V14 (ARCH-01) chuyển sang schema `payment` theo mô hình trên ([ADR-0012](adr/0012-payment-module.md)). Đổi sai vòng đời → 409 `PAYMENT_INVALID_TRANSITION`.
- Đơn COD không có `Payment`; hoàn tiền COD là việc thủ công, chỉ ghi cờ `refundRequired` và việc staff đánh dấu đã hoàn (BD-16, ⏳ M6b).

```java
// Bảng chuyển trong code hiện tại; RET-01 (M6b) thêm RETURN_REQUESTED → DELIVERED
public enum OrderStatus {
  PENDING_PAYMENT, CONFIRMED_COD, PAID, PROCESSING, SHIPPED, DELIVERED,
  RETURN_REQUESTED, RETURNED, CANCELLED, EXPIRED;

  private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
      PENDING_PAYMENT, EnumSet.of(PAID, CONFIRMED_COD, EXPIRED, CANCELLED),
      CONFIRMED_COD,   EnumSet.of(PROCESSING, CANCELLED),
      PAID,            EnumSet.of(PROCESSING, CANCELLED),
      PROCESSING,      EnumSet.of(SHIPPED, CANCELLED),
      SHIPPED,         EnumSet.of(DELIVERED, CANCELLED),
      DELIVERED,       EnumSet.of(RETURN_REQUESTED),
      RETURN_REQUESTED,EnumSet.of(RETURNED));

  public boolean canTransitionTo(OrderStatus next) {
    return ALLOWED.getOrDefault(this, Set.of()).contains(next);
  }
}
```

## 5. Tính giá (Pricing) — Strategy + Chain

```
PricedLine (giá hiệu lực = sale nếu có, ngược lại list)
  ─► SubtotalRule (Σ đơn giá × số lượng)
  ─► PromoCodeRule (chỉ tính trên dòng hợp lệ: không promotionExcluded, đúng category; kiểm tra hạn, lượt, đơn tối thiểu)
  ─► ShippingRule (member, hoặc subtotal − discount ≥ ngưỡng → 0; ngược lại phí cố định)
  ─► PriceBreakdown {subtotal, discount (≤ subtotal), shippingFee, total}
```

Mỗi rule là một `PricingRule` (Strategy). Thêm khuyến mãi mới = thêm class mới, không sửa code cũ (Open/Closed — [G3.01](file:///D:/LearningSE/Lessons/gd3-thiet-ke/01-nguyen-ly.md)).
