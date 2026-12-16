-- V28: who made the last edit of a product (WEB-15). An admin whose save is refused because a
-- colleague saved first (409) is told who that was. catalog.product.updated_at already says when.
-- NULL: never edited since it was created. An account id; accounts live in another schema, so no FK.

ALTER TABLE catalog.product ADD COLUMN updated_by uuid;
