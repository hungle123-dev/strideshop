package com.strideshop.pricing.domain.service;

import com.strideshop.common.domain.model.Money;
import com.strideshop.pricing.domain.model.PriceBreakdown;
import com.strideshop.pricing.domain.model.PricedLine;
import com.strideshop.pricing.domain.model.PricingContext;

/** Subtotal = Σ giá hiện hành × số lượng (FR-CHK-09). Chạy đầu tiên. */
public class SubtotalRule implements PricingRule {

    @Override
    public void apply(PricingContext context, PriceBreakdown.Accumulator breakdown) {
        Money subtotal =
                context.lines().stream()
                        .map(PricedLine::lineTotal)
                        .reduce(Money.zero(context.currency()), Money::plus);
        breakdown.subtotal(subtotal);
    }
}
