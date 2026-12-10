package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.Money;

/** Subtotal = Σ effective unit price × quantity (FR-CHK-09). Should run first. */
public final class SubtotalRule implements PricingRule {

  @Override
  public void apply(PricingContext context, PriceBreakdown.Builder breakdown) {
    Money subtotal =
        context.lines().stream()
            .map(PricedLine::lineTotal)
            .reduce(Money.zero(context.currency()), Money::plus);
    breakdown.subtotal(subtotal);
  }
}
