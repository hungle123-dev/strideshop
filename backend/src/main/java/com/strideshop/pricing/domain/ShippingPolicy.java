package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.Money;
import java.util.Objects;

/** Shipping terms (FR-CHK-10): free from {@code freeThreshold}, otherwise {@code flatFee}. */
public record ShippingPolicy(Money freeThreshold, Money flatFee) {

  public ShippingPolicy {
    Objects.requireNonNull(freeThreshold, "freeThreshold");
    Objects.requireNonNull(flatFee, "flatFee");
    if (!freeThreshold.currency().equals(flatFee.currency())) {
      throw new IllegalArgumentException("Threshold and fee must use the same currency");
    }
  }
}
