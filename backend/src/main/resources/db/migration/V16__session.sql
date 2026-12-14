-- V16: signed-in sessions (AUTH-02; FR-ACC-02, ADR-0003, M4 plan D-4). Access tokens are signed and
-- never stored; only refresh tokens are, as SHA-256: reading this table does not let anybody in.

-- One row per sign-in. Every use of one of its refresh tokens locks this row, so "rotate", "reuse
-- detected" and "sign out" of the same session never run at the same time.
CREATE TABLE identity.session (
  id         uuid        NOT NULL,
  account_id uuid        NOT NULL,
  expires_at timestamptz NOT NULL,           -- 7 days after the last rotation
  revoked_at timestamptz,                    -- signed out, or a used token came back
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  CONSTRAINT pk_session PRIMARY KEY (id),
  CONSTRAINT fk_session_account FOREIGN KEY (account_id) REFERENCES identity.account (id)
    ON DELETE CASCADE
);

-- Used tokens stay: recognising one that comes back is how a stolen token is found out.
CREATE TABLE identity.refresh_token (
  token_hash text        NOT NULL,
  session_id uuid        NOT NULL,
  used_at    timestamptz,                    -- NULL: the one token that can still be exchanged
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT pk_refresh_token PRIMARY KEY (token_hash),
  CONSTRAINT fk_refresh_token_session FOREIGN KEY (session_id) REFERENCES identity.session (id)
    ON DELETE CASCADE,
  CONSTRAINT ck_refresh_token_hash CHECK (token_hash ~ '^[0-9a-f]{64}$')
);
