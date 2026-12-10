package com.strideshop.inventory.domain;

import com.strideshop.shared.domain.SkuId;
import java.util.Objects;

public record ReservationLine(SkuId skuId, int quantity) {

  public ReservationLine {
    Objects.requireNonNull(skuId, "skuId");
    if (quantity < 1) {
      throw new IllegalArgumentException("Quantity must be positive: " + quantity);
    }
  }
}
