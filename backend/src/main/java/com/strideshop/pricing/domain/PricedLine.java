package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.Money;
import com.strideshop.shared.domain.SkuId;
import java.util.Objects;
import java.util.UUID;

/**
 * One cart line as pricing sees it: the current effective price (sale price if any) and the facts
 * promotions need. Built by the application layer from catalog data — pricing never reads the
 * catalog model directly.
 */
public record PricedLine(
    SkuId skuId, UUID categoryId, Money unitPrice, int quantity, boolean promotionExcluded) {

  public PricedLine {
    Objects.requireNonNull(skuId, "skuId");
    Objects.requireNonNull(categoryId, "categoryId");
    Objects.requireNonNull(unitPrice, "unitPrice");
    if (quantity < 1) {
      throw new IllegalArgumentException("Quantity must be positive: " + quantity);
    }
  }

  public Money lineTotal() {
    return unitPrice.times(quantity);
  }
}
