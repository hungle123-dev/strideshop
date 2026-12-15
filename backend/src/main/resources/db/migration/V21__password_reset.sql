-- V21: forgotten password (AUTH-03; FR-ACC-04, docs/08 §1, M4 plan D-12). A link sent by email lets
-- its holder choose a new password once, within 30 minutes. Like refresh tokens, only the SHA-256 of
-- the token is kept: reading this table does not let anybody change a password.

-- One row per account: asking again replaces the link (INSERT … ON CONFLICT), so only the newest
-- email works and the table never holds more rows than there are accounts.
CREATE TABLE identity.password_reset (
  account_id uuid        NOT NULL,
  token_hash text        NOT NULL,
  expires_at timestamptz NOT NULL,           -- 30 minutes after the link was asked for
  used_at    timestamptz,                    -- NULL: the link still works (until expires_at)
  CONSTRAINT pk_password_reset PRIMARY KEY (account_id),
  -- The page sends the token back, not the account: lookups are by hash. Two accounts with the same
  -- token would mean one link opens both, so it is a constraint, not only an index.
  CONSTRAINT uk_password_reset_token UNIQUE (token_hash),
  CONSTRAINT fk_password_reset_account FOREIGN KEY (account_id) REFERENCES identity.account (id)
    ON DELETE CASCADE,
  CONSTRAINT ck_password_reset_token_hash CHECK (token_hash ~ '^[0-9a-f]{64}$')
);
