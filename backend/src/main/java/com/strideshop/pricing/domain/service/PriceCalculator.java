package com.strideshop.pricing.domain.service;

import java.util.List;

import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.pricing.domain.model.PriceBreakdown;
import com.strideshop.pricing.domain.model.PricingContext;
import com.strideshop.pricing.domain.model.ShippingPolicy;

/** Chạy lần lượt các rule tính giá và trả về bảng giá (docs/03 §5). */
public class PriceCalculator {

    private final List<PricingRule> rules;

    public PriceCalculator(List<PricingRule> rules) {
        Preconditions.requireNonNull(rules, "rules");
        if (rules.isEmpty()) {
            throw new IllegalArgumentException("At least one pricing rule is required");
        }
        this.rules = List.copyOf(rules);
    }

    /** Subtotal → mã giảm giá → phí giao hàng. */
    public static PriceCalculator standard(ShippingPolicy shipping) {
        return new PriceCalculator(
                List.of(new SubtotalRule(), new PromoCodeRule(), new ShippingRule(shipping)));
    }

    public PriceBreakdown calculate(PricingContext context) {
        PriceBreakdown.Accumulator breakdown = new PriceBreakdown.Accumulator(context.currency());
        for (PricingRule rule : rules) {
            rule.apply(context, breakdown);
        }
        return breakdown.build();
    }
}
