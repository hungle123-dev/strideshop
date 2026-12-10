package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Money;

/**
 * Applies the customer's promo code, if any (FR-PROMO-01..02). Sale prices and codes stack, except
 * on products excluded from promotions (BD-04, FR-CAT-10). Does not consume a use — that happens
 * when the order is placed ({@link PromoCode#redeem}).
 */
public final class PromoCodeRule implements PricingRule {

  @Override
  public void apply(PricingContext context, PriceBreakdown.Builder breakdown) {
    context
        .promo()
        .ifPresent(
            code -> {
              code.checkUsable(context.now());
              if (breakdown.subtotal().isLessThan(code.rules().minOrderAmount())) {
                throw new DomainException(
                    "PROMO_CODE_INVALID",
                    "Order must be at least "
                        + code.rules().minOrderAmount()
                        + " to use "
                        + code.code());
              }
              Money eligible =
                  context.lines().stream()
                      .filter(code::appliesTo)
                      .map(PricedLine::lineTotal)
                      .reduce(Money.zero(context.currency()), Money::plus);
              if (eligible.isZero()) {
                throw new DomainException(
                    "PROMO_CODE_INVALID", "No item in the cart is eligible for " + code.code());
              }
              breakdown.addDiscount(code.discountFor(eligible));
              breakdown.appliedPromoCode(code.code());
            });
  }
}
