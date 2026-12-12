-- V11: Stripe webhook (ORD-06; FR-CHK-07, FR-CHK-08, BD-09, BD-11, M3 plan DISC-02).

-- FR-CHK-08: Stripe delivers an event at least once. The webhook inserts the event id in the same
-- transaction that marks the order paid (INSERT ... ON CONFLICT DO NOTHING): a second delivery
-- finds the row and changes nothing; if the transaction rolls back, the row goes with it and the
-- retry is processed again. A concurrent duplicate waits on the first insert, then sees the
-- conflict.
CREATE TABLE ordering.processed_webhook_event (
  event_id     text        NOT NULL,              -- Stripe event id, evt_...
  event_type   text        NOT NULL,              -- payment_intent.succeeded, ...
  processed_at timestamptz NOT NULL,
  CONSTRAINT pk_processed_webhook_event PRIMARY KEY (event_id)
);

-- docs/03 §4.2: a payment is never FAILED (a declined card is retried on the same PaymentIntent,
-- BD-14); it ends CANCELED (expired or superseded, ORD-07) or REFUNDED (late payment, BD-11).
-- No row is FAILED yet: V8 had the value, no code ever wrote it.
ALTER TABLE ordering.payment
  DROP CONSTRAINT ck_payment_status,
  ADD CONSTRAINT ck_payment_status
    CHECK (status IN ('PENDING', 'SUCCEEDED', 'CANCELED', 'REFUNDED'));

-- The cart the order was placed from: emptied once the order is certain (COD placed, card paid;
-- D-6), and used by ORD-07 to supersede the cart's previous pending order (BD-09). No FK: the cart
-- module owns that table (docs/05 §1). NULL for orders placed before ORD-06.
ALTER TABLE ordering.orders ADD COLUMN cart_id uuid;
