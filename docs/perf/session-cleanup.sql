-- CART-06: cost of the nightly cleanup queries on realistic volumes (docs/perf/session-cleanup.md).
-- Run on a THROWAWAY database holding the cart and identity schemas (never on a real one: it inserts
-- 2 million rows). See the .md for how to make one.
SET client_min_messages = warning;

-- 200k carts, 90% guest, last change spread over 120 days
INSERT INTO cart.cart (id, customer_id, created_at, updated_at, version)
SELECT gen_random_uuid(), CASE WHEN g % 10 = 0 THEN gen_random_uuid() END,
       now() - (g % 120) * interval '1 day', now() - (random() * 120) * interval '1 day', 0
FROM generate_series(1, 200000) g;
INSERT INTO cart.cart_line (cart_id, position, sku_id, quantity)
SELECT id, 0, gen_random_uuid(), 1 FROM cart.cart;

-- 5k accounts, 100k sessions over 180 days (a third signed out after an hour), 20 tokens each
INSERT INTO identity.account (id, email, password_hash, role, created_at, updated_at, version)
SELECT gen_random_uuid(), 'u' || g || '@example.com', '{noop}xxxxxxxxxxxxxxxxxxxxxxxx', 'CUSTOMER',
       now(), now(), 0
FROM generate_series(1, 5000) g;
CREATE TEMP TABLE acc AS SELECT id, row_number() OVER () rn FROM identity.account;
INSERT INTO identity.session (id, account_id, expires_at, revoked_at, created_at, updated_at)
SELECT gen_random_uuid(), a.id, t + interval '7 days',
       CASE WHEN g % 3 = 0 THEN t + interval '1 hour' END, t, t
FROM (SELECT g, now() - (random() * 180) * interval '1 day' t FROM generate_series(1, 100000) g) s
JOIN acc a ON a.rn = 1 + s.g % 5000;
INSERT INTO identity.refresh_token (token_hash, session_id, used_at, created_at)
SELECT encode(sha256((s.id::text || n)::bytea), 'hex'), s.id, s.created_at, s.created_at
FROM identity.session s, generate_series(1, 20) n;
ANALYZE;

\echo === Q1 first batch of abandoned guest carts
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT id, updated_at FROM cart.cart
WHERE customer_id IS NULL AND updated_at < now() - interval '30 days'
ORDER BY updated_at, id LIMIT 500;

\echo === Q2 a batch half way through (keyset cursor)
SELECT updated_at AS cu, id AS ci FROM cart.cart
WHERE customer_id IS NULL AND updated_at < now() - interval '30 days'
ORDER BY updated_at, id OFFSET 60000 LIMIT 1 \gset
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT id, updated_at FROM cart.cart
WHERE customer_id IS NULL AND updated_at < now() - interval '30 days'
  AND (updated_at, id) > (:'cu', :'ci')
ORDER BY updated_at, id LIMIT 500;

\echo === Q3 delete 500 ended sessions, cascading to their tokens (rolled back)
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
DELETE FROM identity.session WHERE id IN (
  SELECT id FROM identity.session
  WHERE LEAST(expires_at, COALESCE(revoked_at, expires_at)) < now() - interval '30 days'
  LIMIT 500);
ROLLBACK;

\echo === Q4 delete 500 abandoned carts, cascading to their lines (rolled back)
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
DELETE FROM cart.cart WHERE id IN (
  SELECT id FROM cart.cart
  WHERE customer_id IS NULL AND updated_at < now() - interval '30 days'
  ORDER BY updated_at, id LIMIT 500)
AND customer_id IS NULL;
ROLLBACK;

\echo === V25, then Q3 again
CREATE INDEX ix_refresh_token_session_id ON identity.refresh_token (session_id);
ANALYZE identity.refresh_token;
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
DELETE FROM identity.session WHERE id IN (
  SELECT id FROM identity.session
  WHERE LEAST(expires_at, COALESCE(revoked_at, expires_at)) < now() - interval '30 days'
  LIMIT 500);
ROLLBACK;
