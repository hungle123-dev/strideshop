-- V30: one mechanism for "two tabs order the same cart" (REV-07, docs/reviews/2026-12-18-flow-and-tech.md B-4).
--
-- Placing an order now takes the bought items out of the cart in the SAME transaction, checking the
-- cart version the customer was quoted. The cart's own optimistic lock stops a second order from the
-- same cart state, so the two guards added for that in earlier milestones go:
--
-- * uk_orders_pending_cart (V13): one card order waiting per cart, for BD-09 (a new order superseded
--   the old one). BD-09 is gone: the items left the cart when the first order was placed.
-- * uk_orders_cart_version (V22) and its column: one live order per cart state.
--
-- Nothing reads through either index; dropping them needs no plan measurement.
DROP INDEX ordering.uk_orders_pending_cart;
DROP INDEX ordering.uk_orders_cart_version;
ALTER TABLE ordering.orders DROP CONSTRAINT ck_orders_cart_version;
ALTER TABLE ordering.orders DROP COLUMN cart_version;
