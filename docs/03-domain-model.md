# 03 — Mô hình nghiệp vụ (Domain Model, DDD)

| | |
|---|---|
| **Đọc trước** | [G0.03 Value object, entity](file:///D:/LearningSE/Lessons/gd0-nen-tang/03-value-object-entity.md), [G3.09 DDD](file:///D:/LearningSE/Lessons/gd3-thiet-ke/09-ddd.md), [G3.05 Pattern hành vi (State, Strategy)](file:///D:/LearningSE/Lessons/gd3-thiet-ke/05-pattern-behavioral.md) |
| **Dùng cho** | Chia module backend ([04](04-architecture.md)), thiết kế bảng ([05](05-database-design.md)) |

## 1. Bounded Context

Mỗi context là một **module** trong modular monolith (và là ứng viên tách service sau này).

```mermaid
flowchart TB
  subgraph Core["Core domain - lợi thế cạnh tranh"]
    CAT[Catalog]
    INV[Inventory]
    ORD[Ordering / Checkout]
    PRO[Pricing & Promotion]
  end
  subgraph Supporting["Supporting"]
    CART[Cart]
    SRCH[Search]
    CUS[Customer / Identity]
    REV[Review]
    WISH[Wishlist]
    LOY[Loyalty]
    DROP[Drop]
  end
  subgraph Generic["Generic - dùng dịch vụ có sẵn"]
    PAY[Stripe - cổng thanh toán]
    NOTI[Notification - Email]
    MEDIA[Media - S3]
  end
  CART -->|đọc giá, SKU| CAT
  CART -->|tính giá| PRO
  ORD -->|reserve / commit| INV
  ORD -->|snapshot| CART
  ORD -->|PaymentGatewayPort| PAY
  ORD -.event OrderPaid.-> LOY
  ORD -.event OrderStatusChanged.-> NOTI
  CAT -.event ProductChanged.-> SRCH
  INV -.event StockChanged.-> SRCH
  REV -.event ReviewAdded.-> CAT
```

| Context | Trách nhiệm | Không chịu trách nhiệm |
|---|---|---|
| **Catalog** | Category, Product, Colorway, SKU, ảnh, thuộc tính, badge | Số lượng tồn kho, giá khuyến mãi theo mã |
| **Inventory** | `onHand`, `reserved`, `available` mỗi SKU; reservation; sổ biến động | Hiển thị sản phẩm |
| **Pricing & Promotion** | List/sale price, mã giảm giá, tính tổng đơn | Thanh toán |
| **Cart** | Giỏ hàng guest/member, gộp giỏ | Giữ hàng |
| **Ordering** | Checkout, Order, state machine, idempotency; **thanh toán** nằm trong module này: aggregate `Payment` (§4.2), port `PaymentGatewayPort`, adapter Stripe/giả, webhook, refund | Cách cổng thanh toán trừ tiền (Stripe lo, sau port) |
| **Customer** | Tài khoản, địa chỉ, xác thực, vai trò | — |
| **Search** | Read model tối ưu cho lọc/tìm (CQRS) | Là nguồn sự thật |
| **Review / Wishlist / Loyalty / Drop** | Như tên | — |

**Quy tắc giao tiếp giữa context**
1. Gọi đồng bộ **chỉ qua tầng `application`** của module kia: interface use case ở `application/port/driving` và DTO ở `application/dto` (ví dụ `ordering` gọi `inventory` `ReserveStockUseCase`, nhận `ReservationView`). Không import `domain` hay `infrastructure` của module khác, kể cả repository/entity. Không có package `api` riêng: theo khuôn A1A ([ADR-0007](adr/0007-a1a-code-style.md)), `ArchitectureTest` kiểm tra.
2. Phản ứng phụ (xóa giỏ, gửi mail, cộng điểm, cập nhật search index) đi qua **domain event**: listener ở `infrastructure` của module nghe, chỉ được import `domain.event` của module phát (`ArchitectureTest`). Module không được phụ thuộc vòng (`modules_have_no_dependency_cycles`): nếu module phát đã gọi `application` của module kia (ordering → cart), listener đặt ở module phát và gọi use case của module kia (TD-10). Tới M6, event chạy trong cùng app **sau khi transaction commit** (`@TransactionalEventListener(AFTER_COMMIT)`, TD-10): vẫn cùng luồng, nhưng listener lỗi không làm hỏng giao dịch gốc. Bất đồng bộ thật (outbox + broker) ở M6 (TD-02). Lệnh phải thành công cùng giao dịch (giữ hàng, trừ kho) thì gọi trực tiếp theo luật 1, không qua event.
3. Context không dùng chung bảng. Tham chiếu chéo chỉ bằng **ID** (ví dụ Order lưu `skuId`, không lưu object `Sku`).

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
    +effectivePrice() Money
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
- Product chỉ `publish()` được khi có ≥ 1 Colorway có ≥ 1 ảnh và ≥ 1 SKU.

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
    +reserve(qty)
    +release(qty)
    +commit(qty)
    +restock(qty)
    +adjust(delta)
    +level(lowThreshold) StockLevel
  }
  class Reservation {
    <<Aggregate Root>>
    UUID id
    UUID orderId
    List~ReservationLine~ lines
    Instant createdAt
    Instant expiresAt
    ReservationStatus status
    +isExpired(now) bool
  }
  class StockReserver {
    <<Domain Service>>
    +reserveAll(orderId, lines, stockItems, now, ttl) Reservation
    +commit(reservation, stockItems)
    +release(reservation, stockItems)
  }
```

- Mọi id là `UUID` (không bọc thành `OrderId`, `SkuId`… — [ADR-0007](adr/0007-a1a-code-style.md)); inventory chỉ giữ `orderId` của ordering, không phụ thuộc kiểu của module đó.
- `StockReserver` là domain service vì một thao tác đổi nhiều aggregate cùng lúc (nhiều `StockItem` + `Reservation`): kiểm tra hết rồi mới đổi (all-or-nothing), xử lý SKU theo thứ tự UUID của PostgreSQL để khóa DB không deadlock (M3).
- `version` (optimistic locking) và lý do điều chỉnh (`adjust`) thuộc tầng persistence / sổ `inventory_movement`, thêm ở M1.

**Bất biến cốt lõi (NFR-CONS-01)**: `0 ≤ reserved ≤ onHand`, tức `available = onHand − reserved ≥ 0`.

| Thao tác | onHand | reserved | Khi nào |
|---|---|---|---|
| `reserve(q)` | — | +q | Bấm "Đặt hàng" (FR-CHK-02) |
| `release(q)` | — | −q | Hết hạn / hủy trước khi trả tiền (kể cả `SUPERSEDED`, BD-09) |
| `commit(q)` | −q | −q | Thanh toán thành công; đơn COD ngay khi đặt |
| `restock(q)` | +q | — | Hủy đơn đã trừ kho, hàng trả về kho (BD-17) / nhập kho |

### 2.3. Cart

- `Cart` (aggregate root): `cartId`, `customerId?`, `lines: List<CartLine>`, `updatedAt`.
- `CartLine` (value object): `skuId`, `quantity (1..5)`.
- Cart **không** lưu giá — giá luôn được tính lại khi đọc (tránh giá cũ).

### 2.4. Ordering

```mermaid
classDiagram
  class Order {
    <<Aggregate Root>>
    UUID id
    OrderNumber number
    UUID customerId
    Email email
    ShippingAddress shippingAddress
    List~OrderLine~ lines
    OrderCharges charges
    OrderStatus status
    PaymentMethod paymentMethod
    List~StatusChange~ history
    boolean refundRequired
    +place(number, customerId, email, address, lines, charges, method, now)$ Order
    +markPaid(paymentRef, now)
    +expire(now)
    +cancel(reason, now)
    +startProcessing(now)
    +ship(trackingNo, now)
    +deliver(now)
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
- `OrderCharges` do module pricing tính rồi truyền vào; `Order` chỉ kiểm tra `subtotal = Σ dòng` và `total = subtotal − discount + shippingFee`. Ordering không import pricing.
- `refundRequired` bật khi hủy hoặc nhận lại hàng của đơn **đã thu tiền**: đơn thẻ từ `PAID` trở đi, đơn COD từ `DELIVERED` (tiền mặt thu lúc giao). Hủy đơn COD trước khi giao không phải hoàn gì (BD-16).

`OrderLine` là **snapshot** (FR-ORD-02): copy tên, màu, size, giá lúc mua.

### 2.5. Value Object dùng chung

| VO | Quy tắc |
|---|---|
| `Money` | Lưu `long amountMinor` (xu/cent/đồng), không dùng `double`. Cộng trừ chỉ khi cùng `Currency`. |
| `Email` | Chuẩn hóa lowercase, kiểm tra định dạng |
| Slug (`String`) | `[a-z0-9-]+`, sinh từ tên bằng `StringUtils.toSlug` (bỏ dấu tiếng Việt) |
| Mã colorway (`String`) | `[A-Z0-9]{4,12}`, kiểm tra khi `Product.addColorway` |
| `Size` | Nhãn hiển thị (`"40 2/3"`, `"M"`) + `sortOrder` số để sắp đúng thứ tự (39 < 40 < 40⅔). Hệ size (EU/US/UK) chưa mô hình hóa |
| `ShippingAddress` | Tên người nhận, SĐT (chuẩn hóa số VN), dòng địa chỉ, phường/quận/tỉnh; snapshot trong đơn |

## 3. Domain Event

| Event | Phát bởi | Ai nghe | Tác dụng |
|---|---|---|---|
| `ProductPublishedEvent`, `ProductUpdatedEvent` | Catalog | Search | Cập nhật index |
| `StockChangedEvent` | Inventory | Search, Catalog cache | Cập nhật "sold out", "low stock" |
| `OrderPlacedEvent` (có `paymentMethod`) | Ordering | Cart, Notification (chỉ COD) | Đơn **COD**: xóa giỏ, email "đã nhận đơn" (BD-13). Trừ kho COD gọi trực tiếp trong transaction đặt đơn (M3 D-12, TD-10), không qua event |
| `OrderPaidEvent` | Ordering | Cart, Notification, Loyalty | Xóa giỏ, mail, chuẩn bị điểm. Commit reservation gọi trực tiếp trong transaction của webhook, không qua event |
| `OrderCancelledEvent` (có `previousStatus`, `refundRequired`) | Ordering | Inventory, Ordering (refund qua `PaymentGatewayPort`) | `previousStatus = PENDING_PAYMENT` → release; `CONFIRMED_COD`/`PAID`/`PROCESSING`/`SHIPPED` → restock (với `SHIPPED`: staff chỉ hủy khi hàng đã về, BD-17); `refundRequired` → hoàn tiền |
| `OrderDeliveredEvent` | Ordering | Loyalty, Review | Cộng điểm, mở quyền review |
| `OrderReturnedEvent` | Ordering | Inventory (restock), Ordering (refund) | Nhận lại hàng trả |
| ~~`ReservationExpiredEvent`~~ | — | — | Bỏ ở DISC-02: trước khi nhả hàng phải hỏi cổng thanh toán (BD-10), nên job hết hạn nằm ở **ordering** và gọi `inventory.application` để nhả, không chờ event từ inventory |

Event đặt tên ở **thì quá khứ**, mang ID + dữ liệu tối thiểu và `occurredAt`; `eventId` (UUID) để consumer xử lý idempotent được gán khi ghi vào outbox (M6). Event là record `…Event` implements `DomainEvent` trong `ordering/domain/event`; aggregate gom bằng `registerEvent`, service lấy ra bằng `pullDomainEvents()` sau khi lưu rồi publish (xem [14 §5.2](14-backend-structure-conventions.md#52-domain)). Ở mốc M6 dùng **Transactional Outbox** để đảm bảo event không mất ([G9.05](file:///D:/LearningSE/Lessons/gd9-system-design/05-pattern-phan-tan.md)).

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
  RETURN_REQUESTED --> DELIVERED: staff rejects return
  EXPIRED --> [*]
  CANCELLED --> [*]
  RETURNED --> [*]
```

Cài đặt: mỗi trạng thái là một enum có phương thức `canTransitionTo(next)`, hoặc State pattern nếu hành vi mỗi trạng thái khác nhau nhiều. Mọi chuyển trạng thái ghi vào bảng `order_status_history`.

> DISC-02 thêm `PROCESSING → CANCELLED`, `SHIPPED → CANCELLED` (FR-ORD-09) và `RETURN_REQUESTED → DELIVERED` (từ chối trả hàng). Code (`OrderStatus`, M0) thêm các chuyển này ở M4 cùng FR-ORD-09; M3 không cần.

### 4.1. Ai được chuyển trạng thái

| Chuyển | Ai | Mốc |
|---|---|---|
| `→ PENDING_PAYMENT` / `CONFIRMED_COD` | Khách (bấm Đặt hàng) | M3 |
| `PENDING_PAYMENT → PAID` | Webhook cổng thanh toán, hoặc job hết hạn thấy tiền đã thu (BD-10) | M3 |
| `PENDING_PAYMENT → EXPIRED` | Job hết hạn (BD-10) | M3 |
| `PENDING_PAYMENT → CANCELLED` | Hệ thống khi khách đặt đơn mới từ cùng giỏ (`SUPERSEDED`, BD-09, M3); member tự hủy (M4) | M3/M4 |
| `PAID`/`CONFIRMED_COD → CANCELLED` | Member (FR-ORD-06); guest qua staff (BD-15) | M4 |
| `→ PROCESSING → SHIPPED → DELIVERED` | Staff (FR-ORD-07) | M4 |
| `PROCESSING`/`SHIPPED → CANCELLED` | Staff (FR-ORD-09) | M4 |
| `DELIVERED → RETURN_REQUESTED` | Member (FR-ORD-10) | M5 |
| `RETURN_REQUESTED → RETURNED`/`DELIVERED` | Staff | M5 |

### 4.2. Vòng đời thanh toán thẻ (`Payment`)

Một đơn thẻ có đúng một `Payment` (một PaymentIntent, BD-14), hoàn tối đa một lần và luôn hoàn toàn bộ (BD-16).

```mermaid
stateDiagram-v2
  [*] --> PENDING: order placed (CARD)
  PENDING --> SUCCEEDED: payment_intent.succeeded
  PENDING --> CANCELED: expiry / superseded (BD-09, BD-10)
  SUCCEEDED --> REFUNDED: late payment (BD-11) / cancel or return of a paid order
```

- `payment_intent.payment_failed` **không** đổi trạng thái: khách còn thử lại trên cùng PaymentIntent (BD-14); chỉ ghi log mã lỗi.
- `V11` (ORD-06) đổi CHECK thành `PENDING | SUCCEEDED | CANCELED | REFUNDED` (bỏ `FAILED` của `V8`, chưa dòng nào dùng). `Payment.markSucceeded`, `markRefunded` có ở ORD-06; hủy (`CANCELED`) thêm ở ORD-07. Đổi sai vòng đời → 409 `PAYMENT_INVALID_TRANSITION`.
- Đơn COD không có `Payment`; hoàn tiền COD là việc thủ công, chỉ ghi cờ `refundRequired` và việc staff đánh dấu đã hoàn (BD-16, M5).

```java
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
      RETURN_REQUESTED,EnumSet.of(RETURNED, DELIVERED));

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
