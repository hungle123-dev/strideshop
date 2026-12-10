package com.strideshop.ordering.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Money;
import com.strideshop.shared.domain.SkuId;
import java.util.Objects;

/**
 * Snapshot of one bought item (FR-ORD-02): name, color, size, image and price are copied at
 * purchase time, so later catalog changes never alter a past order.
 */
public record OrderLine(
    SkuId skuId,
    String productName,
    String colorName,
    String sizeLabel,
    String imageUrl,
    Money unitPrice,
    int quantity) {

  /** Same limit as the cart (FR-CART-01, BD-03). */
  public static final int MAX_QUANTITY = 5;

  public OrderLine {
    Objects.requireNonNull(skuId, "skuId");
    productName = requireText(productName, "productName");
    colorName = requireText(colorName, "colorName");
    sizeLabel = requireText(sizeLabel, "sizeLabel");
    imageUrl = requireText(imageUrl, "imageUrl");
    Objects.requireNonNull(unitPrice, "unitPrice");
    if (quantity < 1 || quantity > MAX_QUANTITY) {
      throw new DomainException(
          "CART_LINE_LIMIT_EXCEEDED", "Quantity must be 1.." + MAX_QUANTITY + ", got " + quantity);
    }
  }

  public Money lineTotal() {
    return unitPrice.times(quantity);
  }

  private static String requireText(String value, String name) {
    Objects.requireNonNull(value, name);
    if (value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return value.strip();
  }
}
