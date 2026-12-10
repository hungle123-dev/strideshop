package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.Money;
import java.util.Objects;

/**
 * Members ship free; others ship free when the discounted subtotal reaches the threshold, and pay
 * the flat fee otherwise (FR-CHK-10). Must run after all discount rules.
 */
public final class ShippingRule implements PricingRule {

  private final ShippingPolicy policy;

  public ShippingRule(ShippingPolicy policy) {
    this.policy = Objects.requireNonNull(policy, "policy");
  }

  @Override
  public void apply(PricingContext context, PriceBreakdown.Builder breakdown) {
    boolean free =
        context.member() || !breakdown.discountedSubtotal().isLessThan(policy.freeThreshold());
    breakdown.shippingFee(free ? Money.zero(context.currency()) : policy.flatFee());
  }
}
