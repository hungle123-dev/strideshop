-- V13: one order waiting for card payment per cart (ORD-07, REV-02; BD-09).

-- BD-09: a cart has at most one order waiting for card payment. Placing an order looks that order up
-- to supersede it, outside the placing transaction (the provider is called first), so two placings
-- at once could both find none: UNIQUE makes the later one fail instead of holding stock twice.
-- Only PENDING_PAYMENT rows are ever looked up and they are a small, short-lived share of all
-- orders, so the index holds just those. Measured in docs/perf/superseded-order-lookup.md.
CREATE UNIQUE INDEX uk_orders_pending_cart ON ordering.orders (cart_id)
  WHERE status = 'PENDING_PAYMENT';
