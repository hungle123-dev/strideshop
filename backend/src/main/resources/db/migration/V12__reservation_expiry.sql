-- V12: groundwork for the reservation expiry job (ORD-07; FR-CHK-04, BD-10, ADR-0010).

-- ShedLock (M3 plan): every instance schedules the jobs, the one that wins this row runs them.
-- Times are the database's (JdbcTemplateLockProvider.usingDbTime), so instance clocks do not matter.
CREATE TABLE common.shedlock (
  name       varchar(64)  NOT NULL,
  lock_until timestamptz  NOT NULL,
  locked_at  timestamptz  NOT NULL,
  locked_by  varchar(255) NOT NULL,
  CONSTRAINT pk_shedlock PRIMARY KEY (name)
);

-- ORD-07: a hold the job could not close yet (money still on its way, provider down, an error) is
-- skipped until this time, so a batch is never filled by the same undecided holds while other
-- overdue ones wait. Not part of the Reservation aggregate (no version bump): the job's own schedule.
ALTER TABLE inventory.reservation ADD COLUMN expiry_check_after timestamptz;
