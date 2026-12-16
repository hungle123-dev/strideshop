-- V26: the admin hides parts of the catalog instead of deleting them (ADM-01, FR-ADM-01): orders,
-- carts and stock keep pointing at the SKU. Products already have status ARCHIVED for this.
-- The shop shows a row only when none of its parents is hidden.

ALTER TABLE catalog.category
  ADD COLUMN hidden  boolean NOT NULL DEFAULT false,
  ADD COLUMN version bigint  NOT NULL DEFAULT 0; -- optimistic locking, like catalog.product

ALTER TABLE catalog.colorway ADD COLUMN hidden boolean NOT NULL DEFAULT false;
ALTER TABLE catalog.sku      ADD COLUMN hidden boolean NOT NULL DEFAULT false;
