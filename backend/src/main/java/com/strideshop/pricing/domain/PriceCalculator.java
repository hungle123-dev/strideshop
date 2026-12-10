package com.strideshop.pricing.domain;

import java.util.List;
import java.util.Objects;

/** Runs the pricing rules in order and returns the breakdown (docs/03-domain-model.md §5). */
public final class PriceCalculator {

  private final List<PricingRule> rules;

  public PriceCalculator(List<PricingRule> rules) {
    this.rules = List.copyOf(Objects.requireNonNull(rules, "rules"));
    if (this.rules.isEmpty()) {
      throw new IllegalArgumentException("At least one pricing rule is required");
    }
  }

  /** Subtotal → promo code → shipping. */
  public static PriceCalculator standard(ShippingPolicy shipping) {
    return new PriceCalculator(
        List.of(new SubtotalRule(), new PromoCodeRule(), new ShippingRule(shipping)));
  }

  public PriceBreakdown calculate(PricingContext context) {
    PriceBreakdown.Builder breakdown = new PriceBreakdown.Builder(context.currency());
    for (PricingRule rule : rules) {
      rule.apply(context, breakdown);
    }
    return breakdown.build();
  }
}
