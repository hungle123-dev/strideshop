-- V3: PLP indexes (CAT-07). Only what EXPLAIN (ANALYZE) on the seed data (~36,000 SKU) showed the
-- planner actually uses; candidates that were measured and not used are listed in
-- docs/perf/plp-query.md (sold_count, GIN on color_families).

-- Sort by effective price (price_asc / price_desc) and price-range filter: the planner walks this
-- index and stops after one page instead of sorting every colorway.
CREATE INDEX ix_colorway_effective_price
  ON catalog.colorway ((COALESCE(sale_price, list_price)), id);
