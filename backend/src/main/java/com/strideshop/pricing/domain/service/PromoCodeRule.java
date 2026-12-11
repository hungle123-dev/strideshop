package com.strideshop.pricing.domain.service;

import com.strideshop.common.domain.model.Money;
import com.strideshop.pricing.domain.exception.PromoCodeInvalidException;
import com.strideshop.pricing.domain.model.PriceBreakdown;
import com.strideshop.pricing.domain.model.PricedLine;
import com.strideshop.pricing.domain.model.PricingContext;
import com.strideshop.pricing.domain.model.PromoCode;

/**
 * Áp mã giảm giá khách nhập, nếu có (FR-PROMO-01..02). Giá sale và mã cộng dồn được, trừ sản phẩm
 * bị loại khỏi khuyến mãi (BD-04, FR-CAT-10). Không trừ lượt dùng; lượt dùng bị trừ lúc đặt đơn
 * ({@link PromoCode#redeem}).
 */
public class PromoCodeRule implements PricingRule {

    @Override
    public void apply(PricingContext context, PriceBreakdown.Accumulator breakdown) {
        context.promo().ifPresent(code -> applyCode(code, context, breakdown));
    }

    private static void applyCode(
            PromoCode code, PricingContext context, PriceBreakdown.Accumulator breakdown) {
        code.checkUsable(context.now());
        if (breakdown.getSubtotal().isLessThan(code.getRules().minOrderAmount())) {
            throw new PromoCodeInvalidException(
                    "Order must be at least "
                            + code.getRules().minOrderAmount()
                            + " to use "
                            + code.getCode());
        }
        Money eligible =
                context.lines().stream()
                        .filter(code::appliesTo)
                        .map(PricedLine::lineTotal)
                        .reduce(Money.zero(context.currency()), Money::plus);
        if (eligible.isZero()) {
            throw new PromoCodeInvalidException(
                    "No item in the cart is eligible for " + code.getCode());
        }
        breakdown.addDiscount(code.discountFor(eligible));
        breakdown.appliedPromoCode(code.getCode());
    }
}
