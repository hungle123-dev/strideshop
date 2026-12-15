-- V19: a member cancels their order (ORD-09; FR-ORD-06, ADR-0013, M4 plan D-8, D-9).

-- D-9: a hold that was sold (COMMITTED) goes back on the shelf when the order is cancelled. The
-- status is what stops it from being restocked twice; the RESTOCK row in inventory_movement says
-- by how much.
ALTER TABLE inventory.reservation DROP CONSTRAINT ck_reservation_status;
ALTER TABLE inventory.reservation ADD CONSTRAINT ck_reservation_status
  CHECK (status IN ('ACTIVE', 'COMMITTED', 'RELEASED', 'RETURNED'));

-- D-8: the order is cancelled and the refund is asked for in one transaction; the provider is
-- called after commit, and again by the retry job if that call fails. A payment owes a refund
-- while it is PAID with this set; REFUNDED once the provider has paid it back.
ALTER TABLE payment.payment ADD COLUMN refund_requested_at timestamptz;
ALTER TABLE payment.payment ADD CONSTRAINT ck_payment_refund_requested
  CHECK (refund_requested_at IS NULL OR status IN ('PAID', 'REFUNDED'));

-- The retry job looks every minute for refunds still owed: a handful among all payments, so only
-- they are in the index. Measured in docs/perf/refund-retry.md.
CREATE INDEX ix_payment_refund_pending ON payment.payment (refund_requested_at)
  WHERE status = 'PAID' AND refund_requested_at IS NOT NULL;
