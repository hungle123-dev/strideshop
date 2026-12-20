# 05 — Thiết kế cơ sở dữ liệu

| | |
|---|---|
| **Đọc trước** | [G0.17 Lý thuyết CSDL](file:///D:/LearningSE/Lessons/gd0-nen-tang/17-ly-thuyet-csdl.md), [G4.04 SQL](file:///D:/LearningSE/Lessons/gd4-backend/04-sql.md), [G4.05 Index](file:///D:/LearningSE/Lessons/gd4-backend/05-index.md), [G4.06 Transaction](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md), [G4.07 Locking](file:///D:/LearningSE/Lessons/gd4-backend/07-locking-db.md), [G4.08 Migration](file:///D:/LearningSE/Lessons/gd4-backend/08-migration.md), [G4.10 Redis](file:///D:/LearningSE/Lessons/gd4-backend/10-caching-redis.md) |
| **DB** | PostgreSQL 16, migration bằng Flyway |

## 1. Nguyên tắc

1. **Mỗi module sở hữu bảng của mình**, mỗi module một **schema PostgreSQL riêng**: `catalog.*`, `inventory.*`, `ordering.*`… ([M1 plan D-4](sprints/m1-plan.md#2-quyết-định-cần-chốt-đầu-m1)). Không JOIN chéo module trong code nghiệp vụ; báo cáo dùng read model/view riêng.
2. Khóa chính `uuid` do domain sinh (`UUID.randomUUID()`). Tiền lưu `bigint` (đơn vị nhỏ nhất) + `char(3)` currency.
3. Thời gian `timestamptz`, UTC. Mọi bảng có `created_at`, `updated_at`.
4. Bảng có cập nhật đồng thời có cột `version bigint` (optimistic lock).
5. Chuẩn hóa tới 3NF; **denormalize có chủ đích** và ghi rõ lý do (ví dụ `avg_rating` trên product).
6. Migration chỉ **thêm**, không sửa file đã chạy. Thay đổi phá vỡ dùng expand → migrate → contract.

## 2. ERD

`WISHLIST_ITEM` là `cart.wishlist_item`. `REVIEW`, `PROMOTION`, `PROMOTION_REDEMPTION` (⏳ M6b) chưa có bảng. `CUSTOMER` là `identity.account`.

```mermaid
erDiagram
  CATEGORY ||--o{ CATEGORY : parent
  CATEGORY ||--o{ PRODUCT : contains
  PRODUCT ||--|{ COLORWAY : has
  COLORWAY ||--|{ SKU : has
  COLORWAY ||--o{ COLORWAY_IMAGE : has
  COLORWAY ||--o{ COLORWAY_BADGE : tagged
  SKU ||--|| STOCK_ITEM : stock
  STOCK_ITEM ||--o{ INVENTORY_MOVEMENT : logs
  RESERVATION ||--|{ RESERVATION_LINE : has
  CUSTOMER ||--o{ ADDRESS : has
  CUSTOMER ||--o| CART : owns
  CART ||--o{ CART_LINE : has
  CUSTOMER ||--o{ ORDERS : places
  ORDERS ||--|{ ORDER_LINE : has
  ORDERS ||--o{ ORDER_STATUS_HISTORY : logs
  ORDERS ||--o| PAYMENT : "paid_by (order_id, khác schema, không FK)"
  PAYMENT ||--o{ PAYMENT_ATTEMPT : tries
  CUSTOMER ||--o{ WISHLIST_ITEM : saves
  PRODUCT ||--o{ REVIEW : receives
  PROMOTION ||--o{ PROMOTION_REDEMPTION : used

  PRODUCT {
    uuid id PK
    text slug UK
    text name
    text line
    text gender
    uuid category_id FK
    jsonb attributes
    boolean promotion_excluded
    numeric avg_rating
    int review_count
    text status
    timestamptz released_at
  }
  COLORWAY {
    uuid id PK
    uuid product_id FK
    text code UK
    text color_name
    text[] color_families
    bigint list_price
    bigint sale_price
    int sold_count
  }
  SKU {
    uuid id PK
    uuid colorway_id FK
    text code UK
    text size_label
    int size_order
  }
  STOCK_ITEM {
    uuid sku_id PK
    int on_hand
    int reserved
    bigint version
  }
  ORDERS {
    uuid id PK
    text order_number UK
    uuid customer_id
    text email
    text ship_full_name
    text ship_phone
    text ship_line1
    text ship_province
    char currency
    bigint subtotal
    bigint discount
    bigint shipping_fee
    bigint total
    text status
    text payment_method
    text access_token_hash
  }
  PAYMENT {
    uuid id PK
    uuid order_id UK
    text order_number
    bigint amount
    text status
    text paid_ref
  }
  PAYMENT_ATTEMPT {
    uuid id PK
    uuid payment_id FK
    int position
    text provider
    text provider_ref
    text status
  }
  ORDER_LINE {
    uuid id PK
    uuid order_id FK
    uuid sku_id
    text product_name
    text color_name
    text size_label
    bigint unit_price
    int quantity
  }
```

## 3. DDL các bảng quan trọng

> **Nguồn sự thật là file migration** trong `backend/src/main/resources/db/migration/`. DDL dưới đây là bản thiết kế ban đầu để đọc nhanh. Bản thật của catalog (`V1__catalog.sql`, CAT-01) khác ở chỗ: nằm trong schema `catalog`; constraint đặt tên `pk_/fk_/uk_/ck_/ix_`; thêm `product.description`, `colorway.sort_order`, `colorway.updated_at`; ảnh và badge là bảng riêng `colorway_image(colorway_id, position, url)`, `colorway_badge(colorway_id, badge)` (badge `NEW` không lưu vì được tính từ `released_at`); thêm CHECK cho mọi enum, định dạng slug/mã, `PUBLISHED` phải có `released_at`; index cho PLP chưa tạo — đo rồi mới thêm ở CAT-07. `V26__catalog_hide_and_version.sql` (ADM-01) thêm `hidden` cho `category`, `colorway`, `sku` (admin ẩn thay vì xóa) và `category.version`; `product.version` là khóa chung cho cả phối màu và SKU của sản phẩm. `V28__product_updated_by.sql` (WEB-15) thêm `product.updated_by`: id admin sửa gần nhất, NULL khi chưa ai sửa từ lúc tạo; không có FK vì tài khoản thuộc schema `identity`. `colorway_image.url` là đường dẫn trên domain của web: `/media/products/<uuid>.<đuôi>` với ảnh tải lên (ADM-02, file nằm ở kho ảnh S3), `/seed-img/…` với dữ liệu seed.

```sql
-- V1__catalog.sql
CREATE TABLE category (
  id          uuid PRIMARY KEY,
  parent_id   uuid REFERENCES category(id),
  slug        text NOT NULL UNIQUE,
  name        text NOT NULL,
  path        text NOT NULL,              -- materialized path: 'men/shoes/running' để lấy cả cây con
  sort_order  int  NOT NULL DEFAULT 0
);

CREATE TABLE product (
  id                 uuid PRIMARY KEY,
  slug               text NOT NULL UNIQUE,
  name               text NOT NULL,
  description        text,
  line               text NOT NULL CHECK (line IN ('HERITAGE','PERFORMANCE','SPORTSWEAR','OTHER')),
  gender             text NOT NULL CHECK (gender IN ('MEN','WOMEN','KIDS','UNISEX')),
  category_id        uuid NOT NULL REFERENCES category(id),
  attributes         jsonb NOT NULL DEFAULT '{}',   -- {"sport":"running","bestFor":"road","width":"regular"}
  promotion_excluded boolean NOT NULL DEFAULT false,
  avg_rating         numeric(2,1) NOT NULL DEFAULT 0,  -- denormalized, cập nhật khi có review
  review_count       int NOT NULL DEFAULT 0,
  status             text NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','PUBLISHED','ARCHIVED')),
  released_at        timestamptz,
  created_at         timestamptz NOT NULL DEFAULT now(),
  updated_at         timestamptz NOT NULL DEFAULT now(),
  version            bigint NOT NULL DEFAULT 0
);

CREATE TABLE colorway (
  id             uuid PRIMARY KEY,
  product_id     uuid NOT NULL REFERENCES product(id) ON DELETE CASCADE,
  code           text NOT NULL UNIQUE,               -- 'TC3189'
  color_name     text NOT NULL,                      -- 'Midnight Black / Arctic White'
  color_families text[] NOT NULL,                    -- {'black','white'} để lọc
  list_price     bigint NOT NULL CHECK (list_price > 0),
  sale_price     bigint CHECK (sale_price > 0 AND sale_price < list_price),
  currency       char(3) NOT NULL DEFAULT 'VND',
  sold_count     int NOT NULL DEFAULT 0,             -- cho sort top_sellers; cộng khi đơn thành hàng bán, trừ khi đơn đó bị hủy (REV-06, ColorwaySalesJdbcAdapter)
  created_at     timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE sku (
  id           uuid PRIMARY KEY,
  colorway_id  uuid NOT NULL REFERENCES colorway(id) ON DELETE CASCADE,
  code         text NOT NULL UNIQUE,                 -- 'TC3189-42'
  size_label   text NOT NULL,                        -- '42', '8.5 US'
  size_order   int  NOT NULL                         -- để sort size đúng thứ tự
);

-- V2__inventory.sql (bản thật INV-01: schema `inventory`, constraint đặt tên); `reservation` ở V6 (ORD-01)
CREATE TABLE stock_item (
  sku_id    uuid PRIMARY KEY,                        -- tham chiếu bằng ID, không FK chéo module (tùy chọn)
  on_hand   int NOT NULL CHECK (on_hand >= 0),
  reserved  int NOT NULL DEFAULT 0 CHECK (reserved >= 0),
  version   bigint NOT NULL DEFAULT 0,
  CONSTRAINT available_non_negative CHECK (on_hand - reserved >= 0)   -- bất biến NFR-CONS-01 ở mức DB
);

-- bản thật: V27 (ADM-03) thêm cột note, mã RECEIVE; RECEIVE và ADJUST bắt buộc có actor và note
CREATE TABLE inventory_movement (
  id         bigserial PRIMARY KEY,
  sku_id     uuid NOT NULL,
  delta_on_hand  int NOT NULL,
  delta_reserved int NOT NULL,
  reason     text NOT NULL,                          -- RESERVE, RELEASE, COMMIT, RESTOCK, ADJUST
  ref_id     uuid,                                   -- orderId / reservationId
  actor      text,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE reservation (
  id          uuid PRIMARY KEY,
  order_id    uuid NOT NULL UNIQUE,
  status      text NOT NULL CHECK (status IN ('ACTIVE','COMMITTED','RELEASED','RETURNED')),
  expires_at  timestamptz NOT NULL
);
CREATE INDEX ix_reservation_active_expiry ON reservation (expires_at) WHERE status = 'ACTIVE';

-- Bảng của ORD-06 (bản thật ở V11, cột thêm event_type, processed_at; V14 dời sang schema payment
-- thành processed_provider_event); payment: xem "Schema payment", idempotency_key: "Schema common"

CREATE TABLE processed_webhook_event (
  event_id    text PRIMARY KEY,         -- Stripe event id → chống xử lý trùng
  received_at timestamptz NOT NULL DEFAULT now()
);

-- outbox_event, processed_event (V29): "Schema common"
```

### Schema `ordering` (ORD-01, `V5__ordering.sql`)

Đơn lưu **ảnh chụp** lúc đặt (FR-ORD-02): địa chỉ là cột phẳng `ship_*` (không jsonb, adapter JPA tự map như `cart`), dòng hàng chép tên/màu/size/ảnh/giá. Không FK sang `catalog`/`inventory`.

| Bảng | Cột chính | Ràng buộc |
|---|---|---|
| `ordering.orders` | `id`, `order_number`, `customer_id` (NULL = guest), `email`, `ship_full_name`, `ship_phone`, `ship_line1`, `ship_line2`/`ship_ward`/`ship_district` (`''` khi trống), `ship_province`, `currency`, `subtotal`, `discount`, `shipping_fee`, `total`, `payment_method`, `status`, `payment_ref`, `tracking_no`, `refund_required`, `placed_at`, `delivered_at`, `version` | `UNIQUE order_number` + CHECK định dạng `SS-YYYY-NNNNNN`; tiền ≥ 0, `discount ≤ subtotal`, `total = subtotal − discount + shipping_fee` (FR-CHK-09); CHECK enum `payment_method`, `status` |
| `ordering.order_line` | `order_id`, `position`, `sku_id`, `product_name`, `color_name`, `size_label`, `image_url`, `unit_price`, `quantity` | PK (`order_id`, `position`); `UNIQUE (order_id, sku_id)`; `quantity` 1–5 |
| `ordering.order_status_history` | `order_id`, `position`, `from_status` (NULL ở dòng đầu), `to_status`, `changed_at`, `note`, `changed_by` (tài khoản đã đổi; NULL với hệ thống, guest và dòng trước V20) | PK (`order_id`, `position`) — FR-ORD-03; `changed_by` từ ORD-10, không FK sang `identity` |

ORD-05 (`V8__card_payment.sql`; `ordering.payment` bị bỏ ở V14, xem [Schema `payment`](#schema-payment-arch-01-v14__payment_modulesql)):

| Bảng / cột | Cột chính | Ràng buộc |
|---|---|---|
| `ordering.payment` | `id`, `order_id`, `provider` (`STRIPE`/`FAKE`), `provider_ref` (id PaymentIntent), `currency`, `amount`, `status` (`PENDING`/`SUCCEEDED`/`CANCELED`/`REFUNDED` từ V11), `created_at`, `updated_at`, `version` | FK `order_id` → `orders` (xóa theo đơn); `UNIQUE order_id` (mỗi đơn thẻ một PaymentIntent); `UNIQUE (provider, provider_ref)` (webhook ORD-06 tìm theo id này); `amount > 0` |
| `ordering.orders.access_token_hash` | SHA-256 hex của token cookie `order_access` (M3 plan D-10); NULL với đơn của tài khoản (ORD-08) | NULL hoặc đúng 64 ký tự hex |

Không lưu `client_secret`: trình duyệt nhận nó từ `POST /checkout/orders/{n}/payment`, server đọc lại từ Stripe khi cần (REV-01); nó cũng không nằm trong response đặt đơn được lưu ở `common.idempotency_key`. Hai ràng buộc `UNIQUE` là luật dữ liệu (như `uk_orders_order_number`), không phải index thêm cho hiệu năng.

Mã đơn (ORD-12, `V24__order_number_per_year.sql`, thay sequence của M3 plan D-2): bảng `ordering.order_number_counter(year, last_number)`, mỗi năm một dòng; năm lấy từ `Clock` theo giờ Việt Nam (`strideshop.ordering.business-zone`). Số tiếp theo lấy bằng `INSERT … ON CONFLICT (year) DO UPDATE SET last_number = last_number + 1 RETURNING last_number` **trong transaction đặt đơn**: dòng của năm bị khóa tới khi transaction kết thúc, nên hai checkout không bao giờ cùng số; đơn hỏng rollback cả lần tăng, nên số trong năm liền nhau, không lỗ. Mỗi năm đếm lại từ 1, tối đa 999.999 đơn một năm (`OrderNumber.MAX_SEQUENCE`; vượt thì đặt đơn lỗi và bộ đếm không đổi). `PlaceOrderService` khóa dòng tồn kho **trước** khi lấy số: mọi checkout khóa theo thứ tự tồn kho → bộ đếm, nên không deadlock. Đổi lại, từ lúc lấy số tới commit các checkout xếp hàng một-một ở bộ đếm (phần đó chỉ còn ghi đơn, trừ kho / mở thanh toán). Migration khởi tạo bộ đếm từ số lớn nhất đã có trong từng năm, rồi bỏ `order_number_seq`.

REV-01 (`V9__single_currency.sql`, `V10__neutral_catalog_names.sql`):

| Ràng buộc | Luật |
|---|---|
| `ck_colorway_currency`, `ck_orders_currency`, `ck_payment_currency` | `currency = 'VND'` (BD-05: một tiền tệ; trước đó chỉ kiểm định dạng ISO, một colorway USD làm checkout 500) |
| `ck_product_line` | `HERITAGE`, `PERFORMANCE`, `SPORTSWEAR`, `OTHER` (`ORIGINALS` đổi thành `HERITAGE`: không dùng tên dòng sản phẩm của thương hiệu thật). V10 cũng đổi tên màu của dữ liệu seed; dòng đơn là ảnh chụp nên giữ nguyên |

ORD-06 (`V11__stripe_webhook.sql`; hai dòng đầu dời/bỏ ở V14):

| Bảng / cột | Cột chính | Ràng buộc |
|---|---|---|
| `ordering.processed_webhook_event` | `event_id` (Stripe `evt_…`), `event_type`, `processed_at` | PK `event_id`. Ghi bằng `INSERT … ON CONFLICT DO NOTHING` trong cùng transaction đổi đơn sang `PAID` (FR-CHK-08): rollback thì dòng mất theo; hai lần gửi đồng thời thì lần sau chờ lần trước commit rồi thấy trùng |
| `ordering.payment.status` | | CHECK đổi thành `PENDING`, `SUCCEEDED`, `CANCELED`, `REFUNDED` (docs/03 §4.2) |
| `ordering.orders.cart_id` | Giỏ đã đặt ra đơn (NULL với đơn cũ) | Không FK sang `cart` (khác module). Dùng để trừ hàng đã đặt khỏi giỏ sau commit (D-6, TD-17) và cho BD-09 (ORD-07) |

ORD-07 (`V12__reservation_expiry.sql`):

| Bảng / index | Cột chính | Ràng buộc |
|---|---|---|
| `common.shedlock` | `name` (tên job), `lock_until`, `locked_at`, `locked_by` | PK `name`. Bảng chuẩn của ShedLock (`JdbcTemplateLockProvider`, giờ lấy từ DB): mỗi job một dòng, instance nào cập nhật được `lock_until` thì chạy lượt đó |
| `inventory.reservation.expiry_check_after` | Lượt giữ job chưa đóng được (tiền chưa ngã ngũ, lỗi) bị bỏ qua tới lúc này (REV-02) | NULL = chưa hoãn. Không thuộc aggregate `Reservation`, ghi bằng JDBC, không tăng `version`; đo ở [perf/reservation-expiry.md](perf/reservation-expiry.md) |

ORD-07, REV-02 (`V13__one_pending_order_per_cart.sql`):

| Index | Cột chính | Ràng buộc |
|---|---|---|
| ~~`uk_orders_pending_cart`~~ | Bỏ ở V30 (REV-07, [ADR-0016](adr/0016-cart-leaves-at-order.md)) | BD-09 không còn: hàng rời giỏ lúc đặt đơn |

ORD-08 (`V18__customer_orders_index.sql`):

| Index | Cột chính | Dùng cho |
|---|---|---|
| `ix_orders_customer_placed_at` | `ordering.orders (customer_id, placed_at DESC) WHERE customer_id IS NOT NULL` | Danh sách đơn của một tài khoản, mới nhất trước, và đếm tổng. Index một phần vì đơn guest không ai tìm theo tài khoản — đo ở [perf/customer-orders.md](perf/customer-orders.md) |

ORD-11 (`V22__order_cart_version.sql`, M4 plan D-10, TD-18):

| Cột / index | Cột chính | Ràng buộc |
|---|---|---|
| ~~`ordering.orders.cart_version`~~ | Bỏ ở V30 cùng CHECK `ck_orders_cart_version` | Phiên bản giỏ được kiểm ngay trong transaction đặt đơn (khóa lạc quan của giỏ) |
| ~~`uk_orders_cart_version`~~ | Bỏ ở V30 (REV-07) | Cơ chế thứ hai cho cùng bài toán "hai tab đặt một giỏ"; nay chỉ còn khóa lạc quan của giỏ |

Phiên bản giỏ và các dòng hàng được đọc trong **một** câu SELECT (`CartJpaRepository.findWithLinesById`, `LEFT JOIN cart_line`): đọc bằng hai câu thì giữa chúng, request khác có thể đã sửa giỏ và commit, phiên bản đọc được không còn khớp các dòng.

### Schema `payment` (ARCH-01, `V14__payment_module.sql`)

Thanh toán là module riêng ([ADR-0012](adr/0012-payment-module.md)): mỗi đơn trực tuyến một `payment`, tạo trong cùng transaction đặt đơn; mỗi lần khách mở bước trả tiền mà không còn lần thử nào mở thì thêm một `payment_attempt` (một PaymentIntent của Stripe, sau này một giao dịch MoMo). Không FK sang `ordering` (khác module): `order_id`, `order_number` chỉ là giá trị.

| Bảng | Cột chính | Ràng buộc |
|---|---|---|
| `payment.payment` | `id`, `order_id`, `order_number` (gửi cổng, dùng khi đối soát), `currency`, `amount`, `status` (`AWAITING`/`PAID`/`CLOSED`/`REFUNDED`), `paid_ref` (ref của lần thử đã trả), `refund_requested_at` (V19: đơn đã trả bị hủy, phải hoàn; [ADR-0013](adr/0013-refund-on-cancel.md)), `refund_failures`, `refund_retry_after` (V33: lịch thử lại của job hoàn tiền), `created_at`, `updated_at` (Hibernate đặt, TD-19), `version` | `UNIQUE order_id`; `amount > 0`; `currency = 'VND'` (BD-05); `paid_ref` có khi và chỉ khi `PAID`/`REFUNDED` (BD-16: tối đa một lần thử được trả); `refund_requested_at` chỉ có khi `PAID`/`REFUNDED`; index một phần `ix_payment_refund_pending (refund_requested_at) WHERE status = 'PAID' AND refund_requested_at IS NOT NULL` cho job hoàn tiền — đo ở [perf/refund-retry.md](perf/refund-retry.md) |
| `payment.payment_attempt` | `id`, `payment_id`, `position` (1, 2, …), `provider` (`STRIPE`/`FAKE`), `provider_ref`, `status` (`OPEN`/`SUCCEEDED`/`CANCELED`/`REFUNDED`), `created_at`, `updated_at` | FK `payment_id` (xóa theo thanh toán); `UNIQUE (payment_id, position)`: idempotency key gửi cổng là `<paymentId>-<position>`, và hai request cùng thêm lần thử thì một bên lỗi; `UNIQUE (provider_ref, provider)`: webhook tìm theo ref; `position > 0` |
| `payment.processed_provider_event` | `event_id`, `event_type`, `processed_at` | Bảng `ordering.processed_webhook_event` của V11 dời sang (dữ liệu giữ nguyên). Ghi trong cùng transaction với thanh toán `PAID` |

REV-08 (`V31__late_refund.sql`): `payment.late_refund` (`provider_ref` PK, `created_at`) là danh sách tiền tới muộn còn phải hoàn (BD-11). Ghi cùng transaction với lúc biết tiền tới muộn, xóa khi cổng báo đã hoàn xong; job hoàn tiền đọc theo `created_at`. Migration điền sẵn từ các lần thử `SUCCEEDED` không phải `paid_ref`. Không thêm index: bảng chỉ chứa khoản đang nợ, thường trống.

PAY-01 (`V33__refund_backoff.sql`, TD-23): `payment.payment` thêm `refund_failures` (mặc định 0) và `refund_retry_after`; `payment.late_refund` thêm `failures`, `retry_after`. Job chỉ lấy khoản chưa có hẹn hoặc đã tới hẹn; khoản chưa hoàn xong được hẹn 1 phút, 5 phút, 30 phút, 2 giờ, 6 giờ rồi mỗi ngày. Hẹn lại không tăng `version`: chỉ là lịch của job, không phải trạng thái thanh toán. Không thêm index: lọc thêm trên vài dòng mà `ix_payment_refund_pending` đã thu hẹp ([perf/refund-retry.md](perf/refund-retry.md)).

Thêm lần thử (một dòng `payment_attempt` mới) cũng tăng `payment.version`, vì danh sách lần thử là một phần của aggregate (`@OneToMany` một chiều). Hai unique constraint trên `payment_attempt` và `uk_payment_order` là luật dữ liệu, đồng thời là index cho ba đường tra (theo ref, theo đơn, nạp lần thử): đo ở [perf/payment-lookup.md](perf/payment-lookup.md). Không thêm index nào khác.

Chuyển dữ liệu từ `ordering.payment` (V8/V11, một dòng mỗi đơn): mỗi dòng cũ thành một `payment` và một lần thử ở `position` 1. `SUCCEEDED` → `PAID` (lần thử `SUCCEEDED`); `REFUNDED` → `REFUNDED`; dòng của đơn còn `PENDING_PAYMENT` → `AWAITING` (`PENDING` → lần thử `OPEN`); còn lại → `CLOSED`. Đơn thẻ đang chờ mà chưa có dòng nào thì được tạo `payment` `AWAITING`. Rồi `DROP TABLE ordering.payment`.

### Reservation (ORD-01, `V6__inventory_reservation.sql`)

| Bảng | Cột chính | Ràng buộc |
|---|---|---|
| `inventory.reservation` | `id`, `order_id`, `status`, `created_at`, `expires_at`, `version` | `UNIQUE order_id` (mỗi đơn một lượt giữ); CHECK `status IN (ACTIVE, COMMITTED, RELEASED, RETURNED)` (`RETURNED` từ V19: hàng đã bán về lại kho khi hủy đơn, ORD-09), `expires_at > created_at`; index một phần `ix_reservation_active_expiry (expires_at) WHERE status = 'ACTIVE'` — đo ở [perf/reservation-expiry.md](perf/reservation-expiry.md) |
| `inventory.reservation_line` | `reservation_id`, `sku_id`, `quantity` | PK (`reservation_id`, `sku_id`); `quantity > 0` |

### Schema `common` (ORD-04, `V7__idempotency_key.sql`)

| Bảng | Cột chính | Ràng buộc |
|---|---|---|
| `common.idempotency_key` | `idempotency_key` (uuid), `endpoint` (`POST /api/v1/checkout/orders`), `request_hash` (SHA-256 hex của body), `status` (`IN_PROGRESS`/`DONE`), `response_status`, `response_content_type`, `response_location`, `response_body` (text, trả lại nguyên văn nên không dùng jsonb), `response_set_cookie` (V8, mỗi dòng một `Set-Cookie`), `created_at`, `completed_at` | PK (`idempotency_key`, `endpoint`); `DONE` phải có response; hash đúng 64 ký tự hex |

Không có index thêm: mọi truy vấn của filter đi theo khóa chính. Job dọn key > 24 h (ORD-07, `IdempotencyKeyCleanupJob`, mỗi giờ) quét cả bảng: bảng không giữ quá ~25 giờ key nên 12 ms ở 50 nghìn dòng; index `created_at` không đáng thêm một lần ghi cho mọi lần đặt đơn — đo ở [perf/idempotency-cleanup.md](perf/idempotency-cleanup.md).

EVT-01 (`V29__outbox.sql`, [ADR-0014](adr/0014-transactional-outbox.md)):

| Bảng | Cột chính | Ràng buộc |
|---|---|---|
| `common.outbox_event` | `id` (= `eventId`), `event_type` (`OrderPlacedEvent`), `payload` (jsonb), `request_id`, `created_at`, `attempts` (số lần gửi mà không queue nào nhận), `next_attempt_at`, `published_at` (RabbitMQ đã nhận, [ADR-0015](adr/0015-rabbitmq-after-outbox.md)), `failed_at` (đã bỏ cuộc), `last_error` (chỉ tên lỗi, không có dữ liệu cá nhân) | PK `id`; không vừa `published_at` vừa `failed_at`; index một phần `ix_outbox_event_due (next_attempt_at)` chỉ chứa dòng đang chờ ([perf/outbox.md](perf/outbox.md)) |
| `common.processed_event` | `consumer` (`order-email`, `sales-count`; `cart-cleanup` bỏ ở REV-07, `order-confirmation` bỏ ở NOTI-01), `event_id`, `processed_at` | PK (`event_id`, `consumer`). Ghi cùng transaction với việc của bên nhận; bên nhận làm việc ngoài DB (`order-email`) ghi sau khi gửi xong, bằng transaction ngắn riêng (NOTI-01). Không FK sang `outbox_event`: tin có thể tới bên nhận khi vòng giao còn khóa dòng đó, kiểm tra khóa ngoại sẽ phải chờ |

Job `outbox-cleanup` mỗi đêm xóa sự kiện đã gửi quá 7 ngày, và dấu `processed_event` quá **30 ngày** (REV-07, A-5: một tin có thể có bản thứ hai nằm trong queue lỗi lâu hơn một tuần). Sự kiện đã bỏ cuộc không bị xóa.

### Schema `cart` (CART-01, `V4__cart.sql`; CART-05, `V17__one_cart_per_customer.sql`)

Giỏ guest định danh bằng cookie `cart_id` = `cart.id` (D-7); giỏ member tìm theo `customer_id`, và không mở được bằng cookie. Không lưu giá (BD-08), không FK sang `catalog.sku` (ranh giới module).

| Bảng | Cột chính | Ràng buộc |
|---|---|---|
| `cart.cart` | `id`, `customer_id` (NULL = guest), `created_at`, `updated_at` (từ domain, cho job dọn giỏ M5), `version` (optimistic lock; đơn lưu lại số này, ORD-11) | PK `id`; `uk_cart_customer` UNIQUE (`customer_id`): mỗi tài khoản một giỏ, guest không bị ràng buộc vì NULL không trùng nhau |
| `cart.cart_line` | `cart_id`, `position` (thứ tự thêm), `sku_id`, `quantity` | PK (`cart_id`, `position`); `UNIQUE (cart_id, sku_id) DEFERRABLE INITIALLY DEFERRED`; `CHECK quantity BETWEEN 1 AND 5` |
| `cart.wishlist_item` (WISH-01, `V35__wishlist.sql`) | `account_id`, `colorway_code`, `saved_at` | PK (`account_id`, `colorway_code`), mã gồm 4–12 chữ in hoa hoặc chữ số. Không FK sang `identity` hay `catalog`. Gộp theo thứ tự mã với `ON CONFLICT DO NOTHING` để giữ thời điểm lưu cũ |

REV-08 (`V32__cart_restore_notice.sql`): `cart.cart` thêm `restored_from` (mã đơn chưa trả vừa đưa hàng về giỏ, NULL khi khách đã sửa giỏ) và `restored_capped` (có dòng bị cắt về 5). Bảng `cart.merged_cart` (`guest_cart_id` PK, `customer_id`, `merged_at`): giỏ vãng lai đã gộp vào tài khoản nào, để hàng của đơn đặt bằng giỏ đó về đúng giỏ tài khoản; job dọn giỏ xóa dòng quá 30 ngày. Không FK sang `cart.cart`: giỏ vãng lai đã bị xóa lúc gộp.

`cart_line` là `@ElementCollection` + `@OrderColumn(position)`: xóa dòng giữa thì các dòng sau dịch lên trong cùng transaction, nên UNIQUE theo SKU phải kiểm ở cuối transaction (deferred), nếu không sẽ trùng tạm thời giữa các câu UPDATE.

**Thứ tự khóa**: mọi thao tác ghi giỏ động vào dòng `cart` trước, `cart_line` sau. Riêng xóa giỏ thì Hibernate làm ngược (`cart_line` trước), nên `CartPersistenceAdapter.delete` khóa dòng `cart` (`SELECT … FOR UPDATE`) rồi mới xóa; thiếu câu đó thì gộp giỏ và thêm hàng cùng lúc sẽ deadlock.

### Schema `identity` (AUTH-01, AUTH-02, AUTH-03; `V15__identity.sql`, `V16__session.sql`, `V21__password_reset.sql`)

Tài khoản của mọi người đăng nhập, kể cả nhân viên. Module khác chỉ giữ id (`orders.customer_id`, `cart.customer_id`), không FK.

| Bảng | Cột chính | Ràng buộc |
|---|---|---|
| `identity.account` | `id`, `email` (chữ thường), `password_hash` (`{bcrypt}$2a$12$…`), `role`, `created_at`, `updated_at`, `version` | `uk_account_email`; CHECK `email = lower(email)` (để UNIQUE không phân biệt hoa thường), `password_hash` phải có dạng `{thuật toán}…` (không lưu nhầm mật khẩu gốc), enum `role` |
| `identity.session` | `id`, `account_id`, `expires_at` (7 ngày từ lần đổi token cuối), `revoked_at` (đăng xuất, hoặc token bị dùng lại), `created_at`, `updated_at` | FK `account_id` ON DELETE CASCADE |
| `identity.refresh_token` | `token_hash` (SHA-256), `session_id`, `used_at` (NULL = còn đổi được), `created_at` | PK `token_hash`; FK `session_id` ON DELETE CASCADE; CHECK 64 ký tự hex; `ix_refresh_token_session_id` (V25, CART-06) |
| `identity.password_reset` | `account_id`, `token_hash` (SHA-256 của token trong link email), `expires_at` (30 phút sau khi xin), `used_at` (NULL = còn dùng được) | PK `account_id`: **mỗi tài khoản một link**, xin lại thì `INSERT … ON CONFLICT` ghi đè, link cũ hết tác dụng; `uk_password_reset_token` (tra theo token, và hai tài khoản không thể chung một token); FK `account_id` ON DELETE CASCADE; CHECK 64 ký tự hex |

`uk_account_email` là chỗ chống trùng thật sự: truy vấn "email đã có chưa" trước khi băm chỉ để khỏi băm vô ích, hai request cùng lúc đều thấy "chưa có".

Đổi refresh token khóa hai dòng theo thứ tự **token rồi session** (`SELECT … FOR UPDATE`): hai tab cùng token xếp hàng ở dòng token, chủ thật và kẻ trộm cầm hai token khác nhau gặp nhau ở dòng session. Token đã dùng phải giữ lại để nhận ra khi nó quay lại, nên bảng lớn lên tới khi job đêm xóa cả phiên (CART-06, dưới đây).

Đặt lại mật khẩu (AUTH-03) khóa theo thứ tự **link → account → session** trong một transaction: `SELECT … FOR UPDATE` dòng `password_reset` (hai request cùng link xếp hàng ở đây, request sau thấy `used_at`), cập nhật `account`, rồi `UPDATE identity.session SET revoked_at … WHERE account_id = ?` (khóa từng phiên nó sửa; đổi token đang chạy thì xong trước, lần sau thấy phiên đã hủy). Câu này đi theo `account_id` mà **không có index**: đo bằng `EXPLAIN (ANALYZE, BUFFERS)` trên 200.000 phiên (100.000 tài khoản), quét cả bảng mất ~17 ms, và chỉ chạy khi có người đặt lại mật khẩu. Job đêm giữ bảng nhỏ nên chưa cần index.

Dọn dữ liệu cũ (CART-06, job đêm, lô 500, mỗi lô một câu `DELETE` tự commit): giỏ vãng lai (`customer_id IS NULL`) có `updated_at` quá 30 ngày, đọc theo con trỏ `(updated_at, id)` và trừ giỏ đang có đơn thẻ chờ trả (BD-09, hỏi `ordering` qua port); phiên đã kết thúc (sớm hơn giữa `revoked_at` và `expires_at`) quá 30 ngày, token đi theo FK. `ix_refresh_token_session_id` (V25) cho bước xóa token: 500 phiên trên 2 triệu token từ 82 s còn 50–80 ms. Không index `cart.updated_at` và `session.expires_at`: chọn lô quét bảng 30–40 ms mỗi đêm, còn index trên cột đổi ở mọi lần ghi làm mất HOT update. Số đo ở [perf/session-cleanup.md](perf/session-cleanup.md).

### Schema `customer` (CUS-01, `V23__customer_address_book.sql`)

Sổ địa chỉ của người mua (FR-ACC-05, [ADR-0011](adr/0011-bounded-contexts.md)). Tài khoản chỉ được tham chiếu bằng id, không FK sang `identity`.

| Bảng | Cột chính | Ràng buộc |
|---|---|---|
| `customer.address_book` | `account_id`, `default_address_id`, `created_at`, `updated_at`, `version` | PK `account_id` (mỗi tài khoản một sổ); `fk_address_book_default (account_id, default_address_id) → address (account_id, id)` **DEFERRABLE INITIALLY DEFERRED** |
| `customer.address` | `id`, `account_id`, `full_name`, `phone`, `line1`, `line2`, `ward`, `district`, `province` (tối đa 100 ký tự; trường tuỳ chọn là `''`), `created_at` | FK `account_id` ON DELETE CASCADE; `uk_address_account_id (account_id, id)` (đích của FK mặc định, index của nó phục vụ luôn "các địa chỉ của tài khoản"); CHECK `phone ~ '^0[0-9]{9,10}$'` |

- **Một mặc định** là một cột trên sổ chứ không phải cờ trên từng địa chỉ: hai địa chỉ mặc định không biểu diễn được. Kế hoạch M4 ghi index UNIQUE một phần (`WHERE is_default`); cách đó cần hai câu UPDATE mỗi lần đổi mặc định, mà index UNIQUE không hoãn kiểm tra được, nên tuỳ thứ tự Hibernate ghi mà có lúc báo trùng giữa chừng. FK mặc định phải trỏ vào địa chỉ **cùng sổ** (khoá ghép), và hoãn tới commit vì xoá địa chỉ mặc định rồi chọn địa chỉ khác nằm trong một transaction.
- **Tối đa 10**: mọi lần ghi khoá dòng sổ trước (`SELECT … FOR UPDATE`), chưa có sổ thì `INSERT … ON CONFLICT DO NOTHING` rồi khoá. Các lần ghi vào một sổ chạy lần lượt, nên domain đếm đúng; DB không có ràng buộc đếm.

### Schema `search` (SRCH-02, `V34__search_index.sql`, [ADR-0017](adr/0017-search-in-postgresql.md))

Chỉ mục tìm kiếm của module `search`, dựng lại từ `catalog` và `inventory` mỗi phút (job `SearchIndexJob`, ShedLock). Đây là bảng duy nhất mà `search` ghi; nó vẫn chỉ **đọc** bảng của module khác (ADR-0008). Migration bật `unaccent` và `pg_trgm` (`WITH SCHEMA public`).

| Đối tượng | Nội dung | Ghi chú |
|---|---|---|
| `search.fold(text)` | `lower(unaccent(...))`, khai `IMMUTABLE` | Bỏ dấu cả lúc lập chỉ mục lẫn lúc tìm (D-10). Gọi `unaccent` có tên từ điển `public.unaccent`, nên không phụ thuộc `search_path` |
| `search.label` | (`kind`, `code`) → nhãn tiếng Việt của họ màu và môn ("black" → "Đen", "running" → "Chạy bộ") | Để gõ "giày đen" tìm được; khớp với nhãn của frontend |
| `search.listing` | Một dòng mỗi phối màu: `colorway_id` PK, `product_id`, `category_id`, `listed` (đã PUBLISHED và không ẩn), `gender`, `line`, `sport`, `colors[]`, `sizes[]` (chỉ size **còn hàng**), `price` (giá hiệu lực), `on_sale`, `sort_order`, `sold_count` (cho gợi ý khi gõ, SRCH-03), `terms` (`tsvector` của tên, dòng, màu, nhãn, danh mục trên đường đi, môn; đã bỏ dấu), `facet_keys[]` (`gender:MEN`, `color:black`, `size:42`…) | `ix_listing_terms` GIN (`terms`), `ix_listing_category_id`. Job chỉ ghi dòng có gì đổi (`IS DISTINCT FROM`), xóa dòng của phối màu không còn |
| `search.word` | `word` PK: mọi từ trong `terms` của phối màu đang bán | `ix_word_trgm` GIN `gin_trgm_ops`: sửa lỗi gõ bằng `word % token`, lấy tối đa 3 từ gần nhất |

Danh sách PLP (trang, tổng số, giá, hết hàng) vẫn đọc bảng thật như CAT-05; chỉ phần khớp chữ của `q` và số đếm facet đọc `search.listing`, nên hai phần này trễ tối đa 1 phút. Số đo: [perf/search.md](perf/search.md).

## 4. Index cho truy vấn PLP

Truy vấn PLP điển hình (FR-SRCH-01..03):

```sql
SELECT c.id, c.code, p.name, p.line, c.list_price, c.sale_price,
       COALESCE(c.sale_price, c.list_price) AS effective_price, p.avg_rating, p.review_count
FROM colorway c
JOIN product p  ON p.id = c.product_id
JOIN category k ON k.id = p.category_id
WHERE p.status = 'PUBLISHED'
  AND p.gender = 'MEN'
  AND k.path LIKE 'men/shoes%'
  AND c.color_families && ARRAY['black','white']           -- OR trong cùng filter
  AND COALESCE(c.sale_price, c.list_price) BETWEEN 1000000 AND 3000000
  AND EXISTS (SELECT 1 FROM sku s JOIN stock_item st ON st.sku_id = s.id
              WHERE s.colorway_id = c.id AND s.size_label = '42'
                AND st.on_hand - st.reserved > 0)
ORDER BY effective_price ASC, c.id
LIMIT 48 OFFSET 0;
```

Câu trên viết gọn để đọc. Index ứng viên lúc thiết kế, **chỉ dòng giá hiệu lực được tạo** (xem khung "Đã đo"):

| Index | Phục vụ |
|---|---|
| `product (status, gender, category_id)` | Lọc chính |
| `category (path text_pattern_ops)` | `LIKE 'men/shoes%'` |
| `colorway USING gin (color_families)` | Lọc màu `&&` |
| `colorway ((COALESCE(sale_price, list_price)))` | Lọc + sort giá (expression index) |
| `colorway (sold_count DESC)` | Sort top sellers |
| `product USING gin (attributes jsonb_path_ops)` | Lọc sport, bestFor… |
| `sku (colorway_id, size_label)` | EXISTS size |

> **Đã đo (CAT-07)**, xem [perf/plp-query.md](perf/plp-query.md): với ~36.000 SKU chỉ index giá hiệu lực được planner dùng → `V3__plp_indexes.sql` chỉ tạo `ix_colorway_effective_price ((COALESCE(sale_price, list_price)), id)`. Các index còn lại trong bảng trên là ứng viên, đo lại khi dữ liệu ×10 (M6, SRCH-01). Câu truy vấn thật chọn id của trang trong CTE rồi mới tính ảnh/badge/`sold_out` (17 ms → 2,6 ms). PLP nằm ở module `search` ([ADR-0008](adr/0008-search-read-model.md)).

**Phân trang**: OFFSET đủ dùng cho UI (người dùng hiếm khi qua trang 10), API admin cũng dùng OFFSET ([perf/staff-orders.md](perf/staff-orders.md)). Job đọc theo lô thì dùng con trỏ `(cột, id) > (?, ?)`.

**Khi nào chuyển sang OpenSearch?** Đã đo ở SRCH-01 ([perf/search.md](perf/search.md)): ở quy mô hiện tại PostgreSQL với chỉ mục `search.listing` đạt ngưỡng dư nhiều; ở 15.000 sản phẩm thì danh mục gốc và từ khóa một chữ rất rộng vượt ngưỡng. Chủ dự án chọn PostgreSQL ([ADR-0017](adr/0017-search-in-postgresql.md)); xem lại khi dữ liệu tiến tới mức đó hoặc khi cần nhiều bộ lọc hơn (TD-01).

## 5. Concurrency cho tồn kho (trái tim của hệ thống)

Xem đầy đủ lựa chọn trong [ADR-0005](adr/0005-inventory-reservation.md). Tóm tắt cách được chọn — **conditional atomic update**:

```sql
-- Reserve 1 dòng: chỉ thành công khi đủ hàng. Trả về 0 dòng nghĩa là thiếu hàng.
UPDATE stock_item
SET reserved = reserved + :qty, version = version + 1
WHERE sku_id = :skuId AND on_hand - reserved >= :qty;
```

- Một đơn nhiều dòng: chạy trong **một transaction**, **sắp xếp `sku_id` tăng dần** trước khi update để tránh deadlock khi hai đơn khóa chéo nhau ([G0.15](file:///D:/LearningSE/Lessons/gd0-nen-tang/15-concurrency.md)). Dòng nào trả 0 → rollback cả transaction → FR-CHK-03.
- Isolation `READ COMMITTED` là đủ vì điều kiện được kiểm tra **bên trong** câu UPDATE (row lock được giữ tới commit).
- `CHECK (on_hand - reserved >= 0)` là lưới an toàn cuối cùng ở DB.

**Thứ tự khóa khi một transaction đụng nhiều bảng** (REV-02, ORD-12, REV-06, REV-07):

| Đường đi | Thứ tự khóa |
|---|---|
| Đặt đơn (`PlaceOrderService`) | tồn kho (mọi SKU, sắp theo id) → bộ đếm mã đơn → đơn mới → **giỏ** |
| Đóng đơn chờ: hết hạn, khách hủy, đổi cách thanh toán (`PendingOrderCloser`) | tồn kho → thanh toán → đơn → **giỏ** (hàng về giỏ) |
| Webhook báo đã trả (`PaymentRecorder` → `MarkOrderPaidService`) | thanh toán → tồn kho → đơn |
| Hủy đơn đã bán (`OrderCanceller`) | đơn → tồn kho → thanh toán |

Hai dòng đầu chạm cùng kho và cùng giỏ (khách hủy đơn chờ ở tab này trong lúc tab kia đặt đơn), nên **phải** cùng chiều: tồn kho trước, giỏ sau cùng. Trước REV-06 đường đóng đơn khóa thanh toán trước và deadlock thật với đường đặt lại; `OrderCancellationIT.cancelWhileACheckoutHoldsTheStock_waits_doesNotDeadlock` giữ chiều này. Hai dòng sau khác chiều mà không vướng: chỉ đóng được thanh toán khi không còn lần thử `OPEN`, còn webhook báo thành công thì lần thử đó đang `OPEN`, nên hai bên không cùng ghi một thanh toán; đơn đã bán không bao giờ ở đường đóng đơn chờ. Thêm đường mới đụng đơn **chờ tiền** thì khóa tồn kho trước.

| Phương án | Ưu | Nhược | Dùng khi |
|---|---|---|---|
| Conditional UPDATE (chọn) | Đơn giản, 1 round-trip, không oversell | Hot row khi Drop | Mặc định |
| `SELECT … FOR UPDATE` rồi kiểm tra ở Java | Dễ đọc logic | 2 round-trip, giữ lock lâu hơn | Logic kiểm tra phức tạp |
| Optimistic `@Version` + retry | Không giữ lock | Retry bão khi tranh chấp cao | Admin chỉnh tồn kho |
| Redis `DECRBY` + Lua (M8) | Cực nhanh | Phải đồng bộ về DB, phức tạp | Drop với hàng chục nghìn người |

## 6. Transaction boundaries

| Use case | Trong 1 transaction | Ngoài transaction |
|---|---|---|
| Đặt hàng | Reserve, insert order (+ COD: commit tồn kho; thẻ: insert `payment.payment` `AWAITING`); ghi `outbox_event`, lưu câu trả lời cho `Idempotency-Key` (TD-14) | Giành khóa idempotency (tự commit, ORD-04); trừ hàng đã đặt khỏi giỏ, xác nhận, số bán: sau commit, mỗi bên nhận một transaction (ADR-0014); gọi Stripe tạo lần thử (PaymentIntent) ở request riêng `POST /checkout/orders/{n}/payment` sau khi đơn đã commit, rồi ghi `payment_attempt` trong transaction ngắn (**không** gọi HTTP bên ngoài khi đang giữ lock, [G4.06](file:///D:/LearningSE/Lessons/gd4-backend/06-transaction.md)) |
| Webhook thanh toán | Dedupe event, `payment` → PAID, rồi (listener đồng bộ `PaymentSucceededEvent`, ADR-0012) order → PAID, commit tồn kho, ghi `outbox_event` | Trừ hàng đã đặt khỏi giỏ, xác nhận, số bán: sau commit qua outbox; hoàn tiền về muộn gọi Stripe giữa hai transaction ngắn (ADR-0010) |
| Hết hạn giữ hàng (job ORD-07) | Mỗi đơn một transaction: khóa tồn kho, `payment` → CLOSED, release reservation, order → EXPIRED | Đọc lô reservation quá hạn; với từng đơn, module payment hỏi Stripe và hủy các lần thử còn mở, ghi lần thử `CANCELED` (transaction ngắn riêng); rồi mới mở transaction đóng đơn. Không `FOR UPDATE SKIP LOCKED` qua cả lô vì sẽ giữ khóa trong lúc gọi Stripe; hai lần chạy chồng nhau bị chặn bởi ShedLock, `requireActive` của reservation và `@Version` |
| Gộp giỏ (CART-05) | Cộng vào giỏ tài khoản **và** xóa giỏ guest; hoặc gắn `customer_id` cho giỏ guest nếu tài khoản chưa có giỏ. Thua request khác (`version`, `uk_cart_customer`) thì rollback cả hai rồi thử lại, tối đa 5 lần | — |
| Đặt lại từ cùng giỏ (BD-09) | `payment` cũ → CLOSED, đơn cũ → CANCELLED + release, rồi reserve + insert đơn mới (+ `payment` mới) | Hỏi Stripe và hủy lần thử của đơn cũ **trước** transaction. Đơn mới thiếu hàng → rollback, đơn cũ vẫn `PENDING_PAYMENT`, `payment` `AWAITING` với lần thử đã hủy, job dọn sau |
| Khách hủy đơn chờ trả tiền (ORD-09) | Như hết hạn giữ hàng, order → CANCELLED | Hỏi Stripe và hủy lần thử còn mở trước transaction |
| Hủy đơn đã bán (ORD-09, ORD-10, ADR-0013) | order → CANCELLED, restock, đơn đã trả thì ghi nợ hoàn (`payment.refund_requested_at`) | Gọi Stripe hoàn tiền sau commit; chưa xong thì job thử lại, lùi dần (PAY-01). Trừ số bán sau commit qua outbox (`SalesCountConsumer`) |

## 7. Caching

**Hiện tại** chỉ có cache của Next.js (`'use cache'`, [07](07-frontend.md#cache-với-cache-components-nextjs-16)); API đọc thẳng PostgreSQL. Trên staging p95 danh sách 142 ms ở 100 RPS ([perf/staging-k6.md](perf/staging-k6.md)), chưa cần cache ở API.

| Dữ liệu | Làm mới sau | Xóa ngay khi |
|---|---|---|
| Cây danh mục | 5 phút | — |
| Chi tiết sản phẩm, tag `product:<mã màu>` | 10 phút | Admin lưu sản phẩm (`refresh-shop`) |
| Danh sách, tag `product-lists` | 1 phút | Admin lưu sản phẩm |

Tồn kho từng size ở trang sản phẩm, giỏ, checkout không cache: trình duyệt hỏi API.

**Redis** (⏳ M7 rate limit, M8 Drop). Thiết kế dự kiến, chỉ thêm phần cache khi đo thấy cần:

| Key | Nội dung | TTL | Invalidate |
|---|---|---|---|
| `pdp:{colorwayCode}` | Chi tiết sản phẩm (không gồm tồn kho) | 10 phút | Admin sửa sản phẩm |
| `plp:{sha1(query)}` | Một trang kết quả | 60 giây | TTL ngắn, chấp nhận trễ |
| `stock:{colorwayCode}` | Map size → available | 5 giây | TTL ngắn |
| `category:tree` | Cây danh mục | 1 giờ | Admin sửa danh mục |
| `rl:{ip}:{route}` | Bộ đếm rate limit | 60 giây | — |

Pattern: **cache-aside**. Tồn kho hiển thị có thể trễ vài giây; **kiểm tra tồn kho thật luôn ở DB khi reserve**. Chống cache stampede: lock ngắn (`SET NX`) hoặc thêm jitter vào TTL.

## 8. Migration và seed

- Flyway: `backend/src/main/resources/db/migration/V{n}__{mô_tả}.sql`.
- Seed dev: module `devseed`, chạy một lần với profile `seed` khi DB trống, sinh 1.500 sản phẩm (CAT-07).
- Test dùng Testcontainers PostgreSQL thật, chạy migration như production ([G5.03](file:///D:/LearningSE/Lessons/gd5-kiem-thu/03-integration-test.md)).

## 9. Backup & dữ liệu nhạy cảm

- Backup hằng ngày (`pg_dump` hoặc snapshot của nhà cung cấp), thử restore mỗi tháng. Cách làm ở staging: [runbook](runbooks/staging.md#6-backup-và-khôi-phục).
- Không lưu dữ liệu thẻ. Email/SĐT/địa chỉ là PII: không ghi ra log, mask trong trang admin.
