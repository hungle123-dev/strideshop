-- V14: payment becomes its own module and schema (ARCH-01; ADR-0011, ADR-0012, BD-14, BD-16).
--
-- One payment per online order, created with the order; each time the customer pays at a provider
-- is an attempt. Rows of V8 ordering.payment are moved here, then that table is dropped.

CREATE SCHEMA payment;

-- AWAITING takes attempts; PAID once one attempt succeeded (paid_ref); CLOSED when the order ended
-- with no attempt open, so no money can arrive any more (BD-10); REFUNDED when the paid attempt was
-- refunded. No FK to ordering.orders: modules do not share tables (docs/05 §1).
CREATE TABLE payment.payment (
  id           uuid        NOT NULL,
  order_id     uuid        NOT NULL,
  order_number text        NOT NULL,              -- sent to the provider, shown when reconciling
  currency     char(3)     NOT NULL,
  amount       bigint      NOT NULL,              -- smallest unit of currency (BD-05)
  status       text        NOT NULL,
  paid_ref     text,                              -- provider_ref of the attempt that paid
  created_at   timestamptz NOT NULL,
  updated_at   timestamptz NOT NULL,
  version      bigint      NOT NULL DEFAULT 0,
  CONSTRAINT pk_payment PRIMARY KEY (id),
  CONSTRAINT uk_payment_order UNIQUE (order_id),
  CONSTRAINT ck_payment_status CHECK (status IN ('AWAITING', 'PAID', 'CLOSED', 'REFUNDED')),
  CONSTRAINT ck_payment_amount CHECK (amount > 0),
  CONSTRAINT ck_payment_currency CHECK (currency = 'VND'),               -- BD-05, as V9
  CONSTRAINT ck_payment_paid_ref CHECK ((status IN ('PAID', 'REFUNDED')) = (paid_ref IS NOT NULL))
);

-- One row per time the customer pays at a provider (a Stripe PaymentIntent; later a MoMo QR). A
-- declined card is retried on the same attempt (BD-14). The webhook finds the attempt by
-- provider_ref; uk_payment_attempt_ref (provider_ref first) is that lookup's index.
CREATE TABLE payment.payment_attempt (
  id           uuid        NOT NULL,
  payment_id   uuid        NOT NULL,
  position     int         NOT NULL,              -- 1, 2, ...: order of attempts, part of the
                                                  -- idempotency key sent to the provider
  provider     text        NOT NULL,
  provider_ref text        NOT NULL,
  status       text        NOT NULL,
  created_at   timestamptz NOT NULL,
  updated_at   timestamptz NOT NULL,
  CONSTRAINT pk_payment_attempt PRIMARY KEY (id),
  CONSTRAINT fk_payment_attempt_payment FOREIGN KEY (payment_id) REFERENCES payment.payment (id)
    ON DELETE CASCADE,
  -- loading a payment reads its attempts by payment_id: this constraint's index serves it
  CONSTRAINT uk_payment_attempt_position UNIQUE (payment_id, position),
  CONSTRAINT uk_payment_attempt_ref UNIQUE (provider_ref, provider),
  CONSTRAINT ck_payment_attempt_provider CHECK (provider IN ('STRIPE', 'FAKE')),
  CONSTRAINT ck_payment_attempt_status
    CHECK (status IN ('OPEN', 'SUCCEEDED', 'CANCELED', 'REFUNDED')),
  CONSTRAINT ck_payment_attempt_position CHECK (position > 0)
);

-- FR-CHK-08 dedupe of provider events moves with the webhook (V11).
ALTER TABLE ordering.processed_webhook_event SET SCHEMA payment;
ALTER TABLE payment.processed_webhook_event RENAME TO processed_provider_event;
ALTER TABLE payment.processed_provider_event
  RENAME CONSTRAINT pk_processed_webhook_event TO pk_processed_provider_event;

-- Existing payments: one attempt each. A payment still PENDING (or CANCELED) on an order that
-- still waits is AWAITING; on an order that ended it is CLOSED.
INSERT INTO payment.payment
  (id, order_id, order_number, currency, amount, status, paid_ref, created_at, updated_at)
SELECT p.id, p.order_id, o.order_number, p.currency, p.amount,
       CASE
         WHEN p.status = 'SUCCEEDED' THEN 'PAID'
         WHEN p.status = 'REFUNDED' AND o.status NOT IN ('EXPIRED', 'CANCELLED') THEN 'REFUNDED'
         WHEN o.status = 'PENDING_PAYMENT' THEN 'AWAITING'
         ELSE 'CLOSED'
       END,
       CASE
         WHEN p.status = 'SUCCEEDED' THEN p.provider_ref
         WHEN p.status = 'REFUNDED' AND o.status NOT IN ('EXPIRED', 'CANCELLED') THEN p.provider_ref
       END,
       p.created_at, p.updated_at
FROM ordering.payment p
JOIN ordering.orders o ON o.id = p.order_id;

INSERT INTO payment.payment_attempt
  (id, payment_id, position, provider, provider_ref, status, created_at, updated_at)
SELECT gen_random_uuid(), p.id, 1, p.provider, p.provider_ref,
       CASE p.status
         WHEN 'PENDING' THEN 'OPEN'
         WHEN 'SUCCEEDED' THEN 'SUCCEEDED'
         WHEN 'CANCELED' THEN 'CANCELED'
         WHEN 'REFUNDED' THEN 'REFUNDED'
       END,
       p.created_at, p.updated_at
FROM ordering.payment p;

-- Card orders still waiting whose customer never opened the payment step had no row: give them
-- their payment now, as placing the order does from V14 on.
INSERT INTO payment.payment
  (id, order_id, order_number, currency, amount, status, created_at, updated_at)
SELECT gen_random_uuid(), o.id, o.order_number, o.currency, o.total, 'AWAITING',
       o.placed_at, o.placed_at
FROM ordering.orders o
WHERE o.payment_method = 'CARD'
  AND o.status = 'PENDING_PAYMENT'
  AND NOT EXISTS (SELECT 1 FROM ordering.payment p WHERE p.order_id = o.id);

DROP TABLE ordering.payment;
