package com.strideshop.inventory.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.SkuId;

/** Requested quantity exceeds available stock. Maps to HTTP 409 {@code INSUFFICIENT_STOCK}. */
public class InsufficientStockException extends DomainException {

  private final SkuId skuId;
  private final int requested;
  private final int available;

  public InsufficientStockException(SkuId skuId, int requested, int available) {
    super(
        "INSUFFICIENT_STOCK",
        "SKU " + skuId + ": requested " + requested + ", available " + available);
    this.skuId = skuId;
    this.requested = requested;
    this.available = available;
  }

  public SkuId skuId() {
    return skuId;
  }

  public int requested() {
    return requested;
  }

  public int available() {
    return available;
  }
}
