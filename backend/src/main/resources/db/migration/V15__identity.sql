-- V15: identity module (AUTH-01; FR-ACC-01, NFR-SEC-01, ADR-0003, ADR-0011). Accounts of everybody
-- who signs in, staff included. Only the identity module reads or writes these tables; other
-- modules keep the account id only (orders.customer_id, cart.customer_id), no FK across modules.
-- Sessions (refresh tokens) come with sign-in (AUTH-02).

CREATE SCHEMA identity;

CREATE TABLE identity.account (
  id            uuid        NOT NULL,
  email         text        NOT NULL,
  password_hash text        NOT NULL, -- '{bcrypt}$2a$12$…': the prefix says how to verify it
  role          text        NOT NULL,
  created_at    timestamptz NOT NULL,
  updated_at    timestamptz NOT NULL,
  version       bigint      NOT NULL DEFAULT 0,
  CONSTRAINT pk_account PRIMARY KEY (id),
  -- The domain lower-cases every address; the check keeps UNIQUE meaningful for any other writer.
  CONSTRAINT uk_account_email UNIQUE (email),
  CONSTRAINT ck_account_email_lower_case CHECK (email = lower(email)),
  -- A plain-text password can never be stored by mistake.
  CONSTRAINT ck_account_password_hash CHECK (password_hash ~ '^\{[a-z0-9]+\}.{20,}$'),
  CONSTRAINT ck_account_role CHECK (role IN ('CUSTOMER', 'STAFF', 'ADMIN'))
);
