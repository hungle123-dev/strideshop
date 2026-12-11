-- V7: Idempotency-Key for POST /checkout/orders (ORD-04; FR-CHK-05, docs/06 §4.3, M3 plan D-3).
-- Written by IdempotencyFilter in its own short statements (autocommit), outside the business
-- transaction, so a second request with the same key sees the first one at once.

CREATE SCHEMA common;

CREATE TABLE common.idempotency_key (
  idempotency_key       uuid        NOT NULL,
  endpoint              text        NOT NULL,      -- 'POST /api/v1/checkout/orders'
  request_hash          text        NOT NULL,      -- SHA-256 of the body: same key + other body → 422
  status                text        NOT NULL,
  response_status       int,
  response_content_type text,
  response_location     text,
  response_body         text,                      -- replayed byte for byte, so text not jsonb
  created_at            timestamptz NOT NULL,
  completed_at          timestamptz,
  CONSTRAINT pk_idempotency_key PRIMARY KEY (idempotency_key, endpoint),
  CONSTRAINT ck_idempotency_key_status CHECK (status IN ('IN_PROGRESS', 'DONE')),
  CONSTRAINT ck_idempotency_key_done_has_response
    CHECK (status = 'IN_PROGRESS' OR (response_status IS NOT NULL AND completed_at IS NOT NULL)),
  CONSTRAINT ck_idempotency_key_hash CHECK (request_hash ~ '^[0-9a-f]{64}$')
);
