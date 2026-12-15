-- ORD-10: who changed the order status. The account id from identity (no FK across modules);
-- NULL for the system (payment webhook, expiry job), guests and rows written before this column.
ALTER TABLE ordering.order_status_history ADD COLUMN changed_by uuid;
