-- REV-08: an unpaid order that ends puts its items back in the cart (REV-07). Two gaps:
--
-- 1. The customer is not told. Expiry happens while nobody looks, and a line capped at 5 pairs is
--    a cart that changed for no visible reason. The cart remembers the last order that put items
--    back, and whether a line was capped, until the customer edits the cart or places an order.
-- 2. A guest who signs in before the order ends: signing in merges the guest cart into the
--    account's cart and deletes it, so the items had nowhere to go. merged_cart remembers whose
--    cart a deleted guest cart went into. Looked up by its primary key only; rows older than the
--    abandoned-cart retention are purged with the carts.
ALTER TABLE cart.cart
  ADD COLUMN restored_from   text,
  ADD COLUMN restored_capped boolean NOT NULL DEFAULT false;

CREATE TABLE cart.merged_cart (
  guest_cart_id uuid        NOT NULL,
  customer_id   uuid        NOT NULL,
  merged_at     timestamptz NOT NULL,
  CONSTRAINT pk_merged_cart PRIMARY KEY (guest_cart_id)
);
