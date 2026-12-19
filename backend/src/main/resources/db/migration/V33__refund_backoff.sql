-- PAY-01 (TD-23): the refund retry job waits longer after each failure instead of asking the
-- provider every minute forever. A refund that keeps failing no longer sits at the head of the
-- batch: it is skipped until retry_after, so the ones behind it get their turn. Failures counts the
-- retries that did not finish the refund (provider down, refund still processing, given up), and
-- picks the next wait. No new index: ix_payment_refund_pending (V19) only holds the few refunds
-- still owed, the job filters those on retry_after (docs/perf/refund-retry.md).
ALTER TABLE payment.payment
  ADD COLUMN refund_failures    integer     NOT NULL DEFAULT 0,
  ADD COLUMN refund_retry_after timestamptz;

ALTER TABLE payment.late_refund
  ADD COLUMN failures    integer     NOT NULL DEFAULT 0,
  ADD COLUMN retry_after timestamptz;
