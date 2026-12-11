-- V6: stock reservations for checkout (ORD-01; FR-CHK-02..04, ADR-0005, M3 plan D-1). The reserved
-- counter on stock_item says how much is held; these rows say for which order, until when, and
-- which lines to release (expiry job, ORD-07) or commit (payment, ORD-06).

CREATE TABLE inventory.reservation (
  id         uuid        NOT NULL,
  order_id   uuid        NOT NULL,                  -- ordering.orders.id, no FK across modules
  status     text        NOT NULL,
  created_at timestamptz NOT NULL,
  expires_at timestamptz NOT NULL,
  version    bigint      NOT NULL DEFAULT 0,
  CONSTRAINT pk_reservation PRIMARY KEY (id),
  CONSTRAINT uk_reservation_order UNIQUE (order_id), -- one hold per order, also on retry
  CONSTRAINT ck_reservation_status CHECK (status IN ('ACTIVE', 'COMMITTED', 'RELEASED')),
  CONSTRAINT ck_reservation_expiry CHECK (expires_at > created_at)
);

-- The expiry job only ever looks for ACTIVE holds past their time; finished ones are the large
-- majority and stay out of the index. Measured in docs/perf/reservation-expiry.md.
CREATE INDEX ix_reservation_active_expiry ON inventory.reservation (expires_at)
  WHERE status = 'ACTIVE';

CREATE TABLE inventory.reservation_line (
  reservation_id uuid NOT NULL,
  sku_id         uuid NOT NULL,
  quantity       int  NOT NULL,
  CONSTRAINT pk_reservation_line PRIMARY KEY (reservation_id, sku_id),
  CONSTRAINT fk_reservation_line_reservation FOREIGN KEY (reservation_id)
    REFERENCES inventory.reservation (id) ON DELETE CASCADE,
  CONSTRAINT ck_reservation_line_quantity CHECK (quantity > 0)
);
