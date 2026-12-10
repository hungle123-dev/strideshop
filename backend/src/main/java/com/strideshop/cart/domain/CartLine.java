package com.strideshop.cart.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.SkuId;
import java.util.Objects;

/**
 * One SKU in the cart. No price on purpose: prices are recomputed whenever the cart is read, so a
 * cart never shows a stale price (docs/03 §2.3).
 */
public record CartLine(SkuId skuId, int quantity) {

  /** Anti-hoarding limit per SKU (FR-CART-01, BD-03). */
  public static final int MAX_QUANTITY = 5;

  public CartLine {
    Objects.requireNonNull(skuId, "skuId");
    if (quantity < 1) {
      throw new IllegalArgumentException("Quantity must be positive: " + quantity);
    }
    if (quantity > MAX_QUANTITY) {
      throw new DomainException(
          "CART_LINE_LIMIT_EXCEEDED",
          "At most " + MAX_QUANTITY + " of one item per order, got " + quantity);
    }
  }
}
