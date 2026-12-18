-- V29: transactional outbox (EVT-01; TD-02, TD-16, M6 plan D-1..D-5, ADR-0014).

-- One row per domain event that somebody wants to hear about, written in the SAME transaction as the
-- change that caused it: the order and its event are both there, or neither is.
CREATE TABLE common.outbox_event (
  id              uuid        NOT NULL,            -- DomainEvent.eventId
  event_type      text        NOT NULL,            -- 'OrderPlacedEvent'
  payload         jsonb       NOT NULL,
  request_id      text,                            -- log correlation with the request that caused it
  created_at      timestamptz NOT NULL,
  attempts        int         NOT NULL DEFAULT 0,  -- sendings no queue took
  next_attempt_at timestamptz NOT NULL,
  published_at    timestamptz,                     -- RabbitMQ has it (EVT-02)
  failed_at       timestamptz,                     -- given up after the last attempt; a person decides
  last_error      text,
  CONSTRAINT pk_outbox_event PRIMARY KEY (id),
  CONSTRAINT ck_outbox_event_attempts CHECK (attempts >= 0),
  CONSTRAINT ck_outbox_event_one_end CHECK (published_at IS NULL OR failed_at IS NULL)
);

-- The relay's question, at least once a second: what is due? Only waiting rows are in here
-- (docs/perf/outbox.md).
CREATE INDEX ix_outbox_event_due ON common.outbox_event (next_attempt_at)
  WHERE published_at IS NULL AND failed_at IS NULL;

-- Written by the consumer in the same transaction as its own work: an event that arrives twice finds
-- its row and is skipped. No foreign key to outbox_event: the relay holds that row locked while the
-- consumer inserts here from another connection, and the key check would be one more lock on it.
CREATE TABLE common.processed_event (
  consumer     text        NOT NULL,               -- 'cart-cleanup'
  event_id     uuid        NOT NULL,
  processed_at timestamptz NOT NULL,
  CONSTRAINT pk_processed_event PRIMARY KEY (event_id, consumer)
);
