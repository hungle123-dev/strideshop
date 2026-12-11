-- V5: ordering module (ORD-01; FR-ORD-01..03, FR-CHK-09, M3 plan D-2). Only the ordering module
-- reads or writes these tables; SKUs and customers are referenced by id only, no FK into other
-- modules (docs/05 §1). Idempotency keys, payments and webhook events come with ORD-04..06.

CREATE SCHEMA ordering;

-- FR-ORD-01: SS-YYYY-NNNNNN. One sequence for all years (D-2): the year comes from the Clock, the
-- number never resets, so it stays unique. Stops at 999999 (OrderNumber.MAX_SEQUENCE) instead of
-- wrapping round to numbers already used.
CREATE SEQUENCE ordering.order_number_seq AS bigint MINVALUE 1 MAXVALUE 999999 NO CYCLE;

CREATE TABLE ordering.orders (
  id                 uuid        NOT NULL,
  order_number       text        NOT NULL,
  customer_id        uuid,                          -- NULL for a guest order; members come in M4
  email              text        NOT NULL,
  -- Snapshot of the address at checkout. Optional parts are '' rather than NULL, as in the domain.
  ship_full_name     text        NOT NULL,
  ship_phone         text        NOT NULL,
  ship_line1         text        NOT NULL,
  ship_line2         text        NOT NULL DEFAULT '',
  ship_ward          text        NOT NULL DEFAULT '',
  ship_district      text        NOT NULL DEFAULT '',
  ship_province      text        NOT NULL,
  -- Money in the smallest unit of one currency for the whole order (BD-05).
  currency           char(3)     NOT NULL,
  subtotal           bigint      NOT NULL,
  discount           bigint      NOT NULL DEFAULT 0,
  shipping_fee       bigint      NOT NULL,
  total              bigint      NOT NULL,
  payment_method     text        NOT NULL,
  status             text        NOT NULL,
  payment_ref        text,                          -- Stripe PaymentIntent id (ORD-05)
  tracking_no        text,
  refund_required    boolean     NOT NULL DEFAULT false,
  placed_at          timestamptz NOT NULL,
  delivered_at       timestamptz,
  version            bigint      NOT NULL DEFAULT 0,
  CONSTRAINT pk_orders PRIMARY KEY (id),
  CONSTRAINT uk_orders_order_number UNIQUE (order_number),
  CONSTRAINT ck_orders_order_number_format CHECK (order_number ~ '^SS-[0-9]{4}-[0-9]{6}$'),
  CONSTRAINT ck_orders_money_non_negative
    CHECK (subtotal >= 0 AND discount >= 0 AND shipping_fee >= 0),
  CONSTRAINT ck_orders_discount CHECK (discount <= subtotal),
  -- FR-CHK-09: the same rule as OrderCharges, so no code path can store a total that does not add up.
  CONSTRAINT ck_orders_total CHECK (total = subtotal - discount + shipping_fee),
  CONSTRAINT ck_orders_payment_method CHECK (payment_method IN ('CARD', 'COD')),
  CONSTRAINT ck_orders_status CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED_COD', 'PAID',
    'PROCESSING', 'SHIPPED', 'DELIVERED', 'RETURN_REQUESTED', 'RETURNED', 'CANCELLED', 'EXPIRED'))
);

-- FR-ORD-02: what was bought, frozen at checkout. A later catalog change does not touch it.
CREATE TABLE ordering.order_line (
  order_id     uuid   NOT NULL,
  position     int    NOT NULL,
  sku_id       uuid   NOT NULL,
  product_name text   NOT NULL,
  color_name   text   NOT NULL,
  size_label   text   NOT NULL,
  image_url    text   NOT NULL,
  unit_price   bigint NOT NULL,                     -- in orders.currency
  quantity     int    NOT NULL,
  CONSTRAINT pk_order_line PRIMARY KEY (order_id, position),
  CONSTRAINT fk_order_line_order FOREIGN KEY (order_id) REFERENCES ordering.orders (id)
    ON DELETE CASCADE,
  CONSTRAINT uk_order_line_sku UNIQUE (order_id, sku_id),
  CONSTRAINT ck_order_line_position CHECK (position >= 0),
  CONSTRAINT ck_order_line_unit_price CHECK (unit_price >= 0),
  CONSTRAINT ck_order_line_quantity CHECK (quantity BETWEEN 1 AND 5) -- BD-03
);

-- FR-ORD-03: every status change, in order (docs/03 §4). Append-only.
CREATE TABLE ordering.order_status_history (
  order_id    uuid        NOT NULL,
  position    int         NOT NULL,
  from_status text,                                 -- NULL for the first entry (order placed)
  to_status   text        NOT NULL,
  changed_at  timestamptz NOT NULL,
  note        text        NOT NULL DEFAULT '',
  CONSTRAINT pk_order_status_history PRIMARY KEY (order_id, position),
  CONSTRAINT fk_order_status_history_order FOREIGN KEY (order_id) REFERENCES ordering.orders (id)
    ON DELETE CASCADE,
  CONSTRAINT ck_order_status_history_position CHECK (position >= 0)
);
