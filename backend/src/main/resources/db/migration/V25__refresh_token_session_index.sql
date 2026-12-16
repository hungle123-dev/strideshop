-- V25: CART-06 deletes ended sessions; ON DELETE CASCADE then deletes their refresh tokens. Without
-- an index on refresh_token.session_id every deleted session scans the whole token table: 500
-- sessions took 82 s on 2 million tokens, 50-80 ms with this index (docs/perf/session-cleanup.md).
-- session_id is never updated, so the index costs only on insert.
CREATE INDEX ix_refresh_token_session_id ON identity.refresh_token (session_id);
