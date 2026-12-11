package com.strideshop.pricing.domain.service;

import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.pricing.domain.model.PriceBreakdown;
import com.strideshop.pricing.domain.model.PricingContext;
import com.strideshop.pricing.domain.model.ShippingPolicy;

/**
 * Thành viên được miễn phí giao hàng; khách khác được miễn khi subtotal sau giảm đạt ngưỡng, dưới
 * ngưỡng thì trả phí cố định (FR-CHK-10). Phải chạy sau mọi rule giảm giá.
 */
public class ShippingRule implements PricingRule {

    private final ShippingPolicy policy;

    public ShippingRule(ShippingPolicy policy) {
        this.policy = Preconditions.requireNonNull(policy, "policy");
    }

    @Override
    public void apply(PricingContext context, PriceBreakdown.Accumulator breakdown) {
        boolean free =
                context.member()
                        || !breakdown.discountedSubtotal().isLessThan(policy.freeThreshold());
        breakdown.shippingFee(free ? Money.zero(context.currency()) : policy.flatFee());
    }
}
