-- V4: cart module (CART-01; FR-CART-01..03, FR-CART-06, BD-06..08, D-7). Only the cart module
-- reads or writes these tables; a SKU is referenced by id only, no FK into catalog (docs/05 §1).
-- No price is stored: the cart always shows the catalog's current price (BD-08).

CREATE SCHEMA cart;

CREATE TABLE cart.cart (
  id          uuid        NOT NULL,           -- also the value of the guest's cart_id cookie
  customer_id uuid,                           -- NULL for a guest cart; member carts come in M4
  created_at  timestamptz NOT NULL DEFAULT now(),
  updated_at  timestamptz NOT NULL,           -- last change, from the domain (cleanup job in M5)
  version     bigint      NOT NULL DEFAULT 0, -- two tabs editing one cart: last write fails, not lost
  CONSTRAINT pk_cart PRIMARY KEY (id)
);

-- One row per SKU, in the order the customer added them (position = list index).
CREATE TABLE cart.cart_line (
  cart_id  uuid NOT NULL,
  position int  NOT NULL,
  sku_id   uuid NOT NULL,
  quantity int  NOT NULL,
  CONSTRAINT pk_cart_line PRIMARY KEY (cart_id, position),
  CONSTRAINT fk_cart_line_cart FOREIGN KEY (cart_id) REFERENCES cart.cart (id) ON DELETE CASCADE,
  -- Deferred: removing a line shifts the positions after it within one transaction, so a SKU
  -- may briefly sit in two rows before the statement that moves it commits.
  CONSTRAINT uk_cart_line_sku UNIQUE (cart_id, sku_id) DEFERRABLE INITIALLY DEFERRED,
  CONSTRAINT ck_cart_line_position CHECK (position >= 0),
  CONSTRAINT ck_cart_line_quantity CHECK (quantity BETWEEN 1 AND 5) -- FR-CART-01, BD-03
);
