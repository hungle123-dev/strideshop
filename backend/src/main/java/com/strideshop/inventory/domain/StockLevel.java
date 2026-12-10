package com.strideshop.inventory.domain;

/** What customers see per size; the exact count stays internal (docs/06-api-design.md §4.1). */
public enum StockLevel {
  IN_STOCK,
  LOW,
  OUT
}
