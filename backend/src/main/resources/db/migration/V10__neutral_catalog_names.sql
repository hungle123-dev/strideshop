-- V10: no real-brand names in the catalog (CLAUDE.md, docs/00). The product line ORIGINALS and the
-- seed colour names were taken from a real sportswear brand; they become neutral names.
-- Order lines keep the names they were bought with: they are snapshots (FR-ORD-02) and stay as is.

ALTER TABLE catalog.product DROP CONSTRAINT ck_product_line;
UPDATE catalog.product SET line = 'HERITAGE' WHERE line = 'ORIGINALS';
ALTER TABLE catalog.product
  ADD CONSTRAINT ck_product_line CHECK (line IN ('HERITAGE', 'PERFORMANCE', 'SPORTSWEAR', 'OTHER'));

-- Seed data (DevDataSeedService) written before V10: same mapping as the new seed names.
UPDATE catalog.colorway SET color_name = CASE color_name
    WHEN 'Core Black'      THEN 'Midnight Black'
    WHEN 'Cloud White'     THEN 'Arctic White'
    WHEN 'Collegiate Navy' THEN 'Harbor Navy'
    WHEN 'Solar Red'       THEN 'Ember Red'
    WHEN 'Grey Two'        THEN 'Slate Grey'
    WHEN 'Pulse Lime'      THEN 'Citrus Lime'
    WHEN 'Clear Pink'      THEN 'Blush Pink'
    WHEN 'Wonder Beige'    THEN 'Dune Beige'
    ELSE color_name
  END
WHERE color_name IN ('Core Black', 'Cloud White', 'Collegiate Navy', 'Solar Red', 'Grey Two',
                     'Pulse Lime', 'Clear Pink', 'Wonder Beige');
