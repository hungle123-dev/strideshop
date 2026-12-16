-- V24: order numbers count from 1 again every year (ORD-12, TD-11; FR-ORD-01). Replaces the single
-- sequence of V5, which never reset and stopped for good at the 999,999th order of all years.
--
-- One row per year. The next number is taken with INSERT ... ON CONFLICT DO UPDATE ... RETURNING in
-- the transaction that places the order, so:
--   * two checkouts never get the same number: the second waits on the row lock of the first;
--   * a checkout that fails rolls its increment back, so the numbers of a year have no gaps.
-- The row lock is held until that transaction ends; OrderPlacer takes it after the stock locks, so
-- checkouts always lock in the same order (stock, then counter) and cannot deadlock.
CREATE TABLE ordering.order_number_counter (
  year         integer NOT NULL,
  last_number  bigint  NOT NULL,
  CONSTRAINT pk_order_number_counter PRIMARY KEY (year),
  CONSTRAINT ck_order_number_counter_year CHECK (year BETWEEN 2000 AND 9999),
  -- the upper bound (999,999 a year) is OrderNumber.MAX_SEQUENCE: going past it fails the checkout
  -- and rolls the increment back
  CONSTRAINT ck_order_number_counter_last CHECK (last_number >= 1)
);

-- Carry on after the highest number already given in each year, so no new number collides with
-- uk_orders_order_number. SS-YYYY-NNNNNN: the year is characters 4-7, the number 9-14.
INSERT INTO ordering.order_number_counter (year, last_number)
SELECT substring(order_number FROM 4 FOR 4)::integer, max(substring(order_number FROM 9)::bigint)
FROM ordering.orders
GROUP BY 1;

DROP SEQUENCE ordering.order_number_seq;
