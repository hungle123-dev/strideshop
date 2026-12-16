-- V27: an admin receives goods and corrects the count (ADM-03, FR-ADM-02). The ledger already has
-- who (actor) and when; this adds the words the admin typed and a reason code for goods coming in.

ALTER TABLE inventory.inventory_movement ADD COLUMN note text;

ALTER TABLE inventory.inventory_movement DROP CONSTRAINT ck_inventory_movement_reason;
ALTER TABLE inventory.inventory_movement ADD CONSTRAINT ck_inventory_movement_reason
  CHECK (reason IN ('RESERVE', 'RELEASE', 'COMMIT', 'RESTOCK', 'RECEIVE', 'ADJUST'));

-- Every other movement points at its order; one made by hand must say who and why.
ALTER TABLE inventory.inventory_movement ADD CONSTRAINT ck_inventory_movement_by_hand
  CHECK (reason NOT IN ('RECEIVE', 'ADJUST')
         OR (actor IS NOT NULL AND note IS NOT NULL AND btrim(note) <> ''));
