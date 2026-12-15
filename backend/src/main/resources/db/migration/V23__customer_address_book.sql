-- V23: customer module, address book (CUS-01, FR-ACC-05, ADR-0011). An account is referenced by id
-- only, no FK into identity (docs/05 §1). Only the customer module reads or writes these tables.

CREATE SCHEMA customer;

-- One book per account. Every write to a book first locks this row (SELECT … FOR UPDATE), so two
-- requests adding at once run one after the other and the limit of 10 cannot be overshot.
CREATE TABLE customer.address_book (
  account_id         uuid        NOT NULL,
  -- The default is one column on the book rather than a flag on each address: two defaults
  -- cannot be written down at all. NULL exactly when the book is empty (kept by the domain).
  default_address_id uuid,
  created_at         timestamptz NOT NULL DEFAULT now(),
  updated_at         timestamptz NOT NULL,
  version            bigint      NOT NULL DEFAULT 0,
  CONSTRAINT pk_address_book PRIMARY KEY (account_id)
);

-- Same rules as an order's shipping address (FR-CHK-01): a saved address can always be ordered to.
-- Optional fields are '' rather than NULL. phone is normalised to 10–11 digits starting with 0.
CREATE TABLE customer.address (
  id         uuid         NOT NULL,
  account_id uuid         NOT NULL,
  full_name  varchar(100) NOT NULL,
  phone      varchar(11)  NOT NULL,
  line1      varchar(100) NOT NULL,
  line2      varchar(100) NOT NULL DEFAULT '',
  ward       varchar(100) NOT NULL DEFAULT '',
  district   varchar(100) NOT NULL DEFAULT '',
  province   varchar(100) NOT NULL,
  created_at timestamptz  NOT NULL,
  CONSTRAINT pk_address PRIMARY KEY (id),
  CONSTRAINT fk_address_book FOREIGN KEY (account_id)
    REFERENCES customer.address_book (account_id) ON DELETE CASCADE,
  -- Target of the default's FK below; its index also serves "the addresses of this account".
  CONSTRAINT uk_address_account_id UNIQUE (account_id, id),
  CONSTRAINT ck_address_phone CHECK (phone ~ '^0[0-9]{9,10}$')
);

-- The default must be an address of the same book. Deferred: removing the default address and
-- naming the next one happen in one transaction, in whichever order Hibernate flushes them.
ALTER TABLE customer.address_book
  ADD CONSTRAINT fk_address_book_default FOREIGN KEY (account_id, default_address_id)
    REFERENCES customer.address (account_id, id) DEFERRABLE INITIALLY DEFERRED;
