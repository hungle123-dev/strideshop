-- V2: inventory module (INV-01; NFR-CONS-01, ADR-0005). Only the inventory module reads or writes
-- these tables; a SKU is referenced by id only, no FK into catalog (docs/05 §1).
-- The reservation table comes with checkout (M3).

CREATE SCHEMA inventory;

CREATE TABLE inventory.stock_item (
  sku_id   uuid   NOT NULL,
  on_hand  int    NOT NULL,
  reserved int    NOT NULL DEFAULT 0,
  version  bigint NOT NULL DEFAULT 0, -- bumped by every write, also by the conditional UPDATE
  CONSTRAINT pk_stock_item PRIMARY KEY (sku_id),
  CONSTRAINT ck_stock_item_on_hand CHECK (on_hand >= 0),
  CONSTRAINT ck_stock_item_reserved CHECK (reserved >= 0),
  -- Last safety net for NFR-CONS-01: never sell more than is on hand.
  CONSTRAINT ck_stock_item_available CHECK (on_hand - reserved >= 0)
);

-- Append-only audit trail of every stock change.
CREATE TABLE inventory.inventory_movement (
  id             bigint      GENERATED ALWAYS AS IDENTITY,
  sku_id         uuid        NOT NULL,
  delta_on_hand  int         NOT NULL,
  delta_reserved int         NOT NULL,
  reason         text        NOT NULL,
  ref_id         uuid,                 -- orderId / reservationId
  actor          text,
  created_at     timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT pk_inventory_movement PRIMARY KEY (id),
  CONSTRAINT ck_inventory_movement_reason
    CHECK (reason IN ('RESERVE', 'RELEASE', 'COMMIT', 'RESTOCK', 'ADJUST')),
  CONSTRAINT ck_inventory_movement_not_empty CHECK (delta_on_hand <> 0 OR delta_reserved <> 0)
);
CREATE INDEX ix_inventory_movement_sku_id ON inventory.inventory_movement (sku_id, created_at);
