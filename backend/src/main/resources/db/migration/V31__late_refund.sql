-- REV-08: money that arrives for an attempt the payment no longer accepts (order ended, or paid by
-- another attempt) must go back (BD-11). Until now only the provider's webhook redelivery retried
-- that refund, and Stripe stops redelivering after three days. One row = one refund still owed;
-- written in the transaction that learns about the money, deleted in the one that records the
-- refund done. The retry job reads the whole table oldest first: it only ever holds the few
-- refunds not done yet, so the primary key is the only index it needs.
CREATE TABLE payment.late_refund (
  provider_ref text        NOT NULL,
  created_at   timestamptz NOT NULL,
  CONSTRAINT pk_late_refund PRIMARY KEY (provider_ref)
);

-- Late money recorded before this table: a SUCCEEDED attempt that is not the one the payment was
-- paid with. A REFUNDED attempt is already done.
INSERT INTO payment.late_refund (provider_ref, created_at)
SELECT a.provider_ref, a.updated_at
FROM payment.payment_attempt a
JOIN payment.payment p ON p.id = a.payment_id
WHERE a.status = 'SUCCEEDED' AND a.provider_ref IS DISTINCT FROM p.paid_ref;
