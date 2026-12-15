-- V22: one live order per state of a cart (ORD-11; TD-18, M4 plan D-10).

-- The cart's version (cart.cart.version, bumped on every change) when the order was placed. With
-- cart_id it names exactly the contents that were bought. Orders placed before V22 keep NULL, and
-- NULLs never collide in a UNIQUE index.
ALTER TABLE ordering.orders ADD COLUMN cart_version bigint;
ALTER TABLE ordering.orders ADD CONSTRAINT ck_orders_cart_version
  CHECK (cart_version IS NULL OR cart_id IS NOT NULL);

-- Two tabs placing an order from the same cart at once both read the same version and both pass
-- every check: the purchased items leave the cart only after commit, so locking the cart row would
-- not stop the second tab either. The later INSERT waits for the first transaction and fails here
-- (409 CART_ALREADY_ORDERED). A cancelled or expired order no longer counts, so the cart can be
-- ordered again; a card order superseded by BD-09 is CANCELLED before the new one is inserted.
-- No query reads through this index; insert cost measured in docs/perf/order-cart-version.md.
CREATE UNIQUE INDEX uk_orders_cart_version ON ordering.orders (cart_id, cart_version)
  WHERE status NOT IN ('CANCELLED', 'EXPIRED');
