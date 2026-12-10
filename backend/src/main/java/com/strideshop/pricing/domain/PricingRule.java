package com.strideshop.pricing.domain;

/**
 * One step of the price calculation (Strategy, run as a chain by {@link PriceCalculator}). Adding a
 * promotion type means adding a rule, not editing the calculator (Open/Closed).
 */
@FunctionalInterface
public interface PricingRule {

  void apply(PricingContext context, PriceBreakdown.Builder breakdown);
}
