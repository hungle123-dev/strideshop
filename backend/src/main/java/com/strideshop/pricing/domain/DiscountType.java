package com.strideshop.pricing.domain;

public enum DiscountType {
  /** A percentage of the eligible amount, e.g. 10%. */
  PERCENT,
  /** A fixed amount, capped at the eligible amount. */
  FIXED
}
