-- V8: card payments and guest access to the order confirmation page (ORD-05; FR-CHK-06,
-- M3 plan D-4, D-10).

-- One row per card order: the PaymentIntent the gateway created for it. The webhook (ORD-06) finds
-- it again by provider_ref. The client secret is not stored: only the browser that placed the
-- order needs it, and it gets it in the response.
CREATE TABLE ordering.payment (
  id           uuid        NOT NULL,
  order_id     uuid        NOT NULL,
  provider     text        NOT NULL,
  provider_ref text        NOT NULL,              -- Stripe PaymentIntent id, pi_...
  currency     char(3)     NOT NULL,
  amount       bigint      NOT NULL,              -- smallest unit of currency (BD-05)
  status       text        NOT NULL,
  created_at   timestamptz NOT NULL,
  updated_at   timestamptz NOT NULL,
  version      bigint      NOT NULL DEFAULT 0,
  CONSTRAINT pk_payment PRIMARY KEY (id),
  CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES ordering.orders (id)
    ON DELETE CASCADE,
  CONSTRAINT uk_payment_order UNIQUE (order_id),
  CONSTRAINT uk_payment_provider_ref UNIQUE (provider, provider_ref),
  CONSTRAINT ck_payment_provider CHECK (provider IN ('STRIPE', 'FAKE')),
  CONSTRAINT ck_payment_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED')),
  CONSTRAINT ck_payment_amount CHECK (amount > 0)
);

-- D-10: SHA-256 (hex) of the token in the order_access cookie. Only the hash is kept, so reading
-- the table does not let anyone open the order. NULL for orders placed before ORD-05.
ALTER TABLE ordering.orders
  ADD COLUMN access_token_hash text,
  ADD CONSTRAINT ck_orders_access_token_hash
    CHECK (access_token_hash IS NULL OR access_token_hash ~ '^[0-9a-f]{64}$');

-- ORD-04 replays a stored response; the order_access cookie must come back with it, or a client
-- that lost the first response could never open its confirmation page. One Set-Cookie per line.
ALTER TABLE common.idempotency_key ADD COLUMN response_set_cookie text;
