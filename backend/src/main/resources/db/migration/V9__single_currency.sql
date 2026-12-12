-- V9: the whole shop uses one currency (BD-05): every amount is VND, in its smallest unit (1 đồng).
-- Before this the columns accepted any ISO code, and a single non-VND colorway made checkout fail
-- with a 500 when Money added amounts of two currencies. Admin (M5) still validates its input; this
-- is the last safety net, like ck_stock_item_available.

ALTER TABLE catalog.colorway
  DROP CONSTRAINT ck_colorway_currency,
  ADD CONSTRAINT ck_colorway_currency CHECK (currency = 'VND');

ALTER TABLE ordering.orders
  ADD CONSTRAINT ck_orders_currency CHECK (currency = 'VND');

ALTER TABLE ordering.payment
  ADD CONSTRAINT ck_payment_currency CHECK (currency = 'VND');
