-- WISH-01. Each favourite is independent. No cross-schema FK: keep the reference
-- when a colourway is withdrawn, and allow its owner to remove it.
CREATE TABLE cart.wishlist_item (
  account_id    uuid        NOT NULL,
  colorway_code text        NOT NULL,
  saved_at      timestamptz NOT NULL,
  CONSTRAINT pk_wishlist_item PRIMARY KEY (account_id, colorway_code),
  CONSTRAINT ck_wishlist_code CHECK (colorway_code ~ '^[A-Z0-9]{4,12}$')
);
