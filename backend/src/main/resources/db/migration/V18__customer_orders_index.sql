-- ORD-08: the orders of one account, newest first (docs/perf/customer-orders.md).
-- Guest orders stay out of the index: nobody looks them up by customer.
CREATE INDEX ix_orders_customer_placed_at ON ordering.orders (customer_id, placed_at DESC)
  WHERE customer_id IS NOT NULL;
