package com.strideshop.pricing.domain.service;

import static com.strideshop.pricing.domain.model.PricingFixtures.NOW;
import static com.strideshop.pricing.domain.model.PricingFixtures.SHOES;
import static com.strideshop.pricing.domain.model.PricingFixtures.USD;
import static com.strideshop.pricing.domain.model.PricingFixtures.apparel;
import static com.strideshop.pricing.domain.model.PricingFixtures.excluded;
import static com.strideshop.pricing.domain.model.PricingFixtures.openRules;
import static com.strideshop.pricing.domain.model.PricingFixtures.rules;
import static com.strideshop.pricing.domain.model.PricingFixtures.shoe;
import static com.strideshop.pricing.domain.model.PricingFixtures.usd;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.strideshop.common.domain.error.DomainException;
import com.strideshop.common.domain.model.Money;
import com.strideshop.pricing.domain.model.PriceBreakdown;
import com.strideshop.pricing.domain.model.PricedLine;
import com.strideshop.pricing.domain.model.PricingContext;
import com.strideshop.pricing.domain.model.PromoCode;
import com.strideshop.pricing.domain.model.ShippingPolicy;

/** FR-CHK-09, FR-CHK-10, FR-PROMO-01..02, FR-CAT-10, BD-04. */
class PriceCalculatorTest {

    /** Free shipping from 100.00, otherwise 8.00. */
    private static final ShippingPolicy SHIPPING = new ShippingPolicy(usd(10_000), usd(800));

    private final PriceCalculator calculator = PriceCalculator.standard(SHIPPING);

    private static PricingContext guest(List<PricedLine> lines, PromoCode code) {
        return new PricingContext(lines, false, code, NOW, USD);
    }

    private static String codeOf(Throwable e) {
        return ((DomainException) e).getCode();
    }

    @Nested
    class Subtotal {
        @Test
        void sumsUnitPriceTimesQuantity() {
            PriceBreakdown b =
                    calculator.calculate(guest(List.of(shoe(5_000, 2), apparel(2_500, 1)), null));

            assertThat(b.getSubtotal()).isEqualTo(usd(12_500));
            assertThat(b.getDiscount()).isEqualTo(usd(0));
            assertThat(b.getAppliedPromoCode()).isNull();
        }
    }

    @Nested
    class Shipping {
        @Test
        void belowThreshold_payFlatFee() {
            PriceBreakdown b = calculator.calculate(guest(List.of(shoe(9_999, 1)), null));

            assertThat(b.getShippingFee()).isEqualTo(usd(800));
            assertThat(b.getTotal()).isEqualTo(usd(10_799));
        }

        @Test
        void atThreshold_isFree() {
            PriceBreakdown b = calculator.calculate(guest(List.of(shoe(10_000, 1)), null));

            assertThat(b.getShippingFee()).isEqualTo(usd(0));
            assertThat(b.getTotal()).isEqualTo(usd(10_000));
        }

        @Test
        void members_alwaysShipFree() {
            PricingContext ctx = new PricingContext(List.of(shoe(1_000, 1)), true, null, NOW, USD);

            assertThat(calculator.calculate(ctx).getShippingFee()).isEqualTo(usd(0));
        }

        @Test
        void thresholdUsesAmountAfterDiscount() {
            // 110.00 - 20% = 88.00 < 100.00 → pays shipping
            PromoCode p = PromoCode.percentOff("SAVE20", 20, openRules());

            PriceBreakdown b = calculator.calculate(guest(List.of(shoe(11_000, 1)), p));

            assertThat(b.getDiscount()).isEqualTo(usd(2_200));
            assertThat(b.getShippingFee()).isEqualTo(usd(800));
            assertThat(b.getTotal()).isEqualTo(usd(9_600));
        }
    }

    @Nested
    class Promo {
        @Test
        void percentCode_appliesToEligibleLinesOnly() {
            // shoe 100.00 eligible, excluded 50.00 not → 10% of 100.00
            PromoCode p = PromoCode.percentOff("TEN", 10, openRules());

            PriceBreakdown b =
                    calculator.calculate(guest(List.of(shoe(10_000, 1), excluded(5_000, 1)), p));

            assertThat(b.getSubtotal()).isEqualTo(usd(15_000));
            assertThat(b.getDiscount()).isEqualTo(usd(1_000));
            assertThat(b.getAppliedPromoCode()).isEqualTo("TEN");
        }

        @Test
        void categoryScopedCode_onlyDiscountsThatCategory() {
            PromoCode p = PromoCode.percentOff("SHOES50", 50, rules(10, 0, Set.of(SHOES)));

            PriceBreakdown b =
                    calculator.calculate(guest(List.of(shoe(4_000, 1), apparel(6_000, 1)), p));

            assertThat(b.getDiscount()).isEqualTo(usd(2_000));
        }

        @Test
        void noEligibleLine_isInvalid() {
            PromoCode p = PromoCode.percentOff("TEN", 10, openRules());

            assertThatThrownBy(() -> calculator.calculate(guest(List.of(excluded(5_000, 1)), p)))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("PROMO_CODE_INVALID"));
        }

        @Test
        void belowMinimumOrder_isInvalid() {
            PromoCode p = PromoCode.amountOff("MIN50", usd(1_000), rules(10, 5_000, Set.of()));

            assertThatThrownBy(() -> calculator.calculate(guest(List.of(shoe(4_999, 1)), p)))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("PROMO_CODE_INVALID"));
            assertThat(calculator.calculate(guest(List.of(shoe(5_000, 1)), p)).getDiscount())
                    .isEqualTo(usd(1_000));
        }

        @Test
        void expiredCode_isRejected() {
            PromoCode p = PromoCode.percentOff("OLD", 10, openRules());
            PricingContext late =
                    new PricingContext(
                            List.of(shoe(1_000, 1)), false, p, NOW.plus(Duration.ofDays(40)), USD);

            assertThatThrownBy(() -> calculator.calculate(late))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("PROMO_CODE_EXPIRED"));
        }

        @Test
        void calculatingDoesNotConsumeAUse() {
            PromoCode p = PromoCode.percentOff("TEN", 10, openRules());

            calculator.calculate(guest(List.of(shoe(10_000, 1)), p));

            assertThat(p.getUsedCount()).isZero();
        }
    }

    @Nested
    class Extensibility {
        /** Open/Closed: a new rule plugs in without touching PriceCalculator. */
        @Test
        void customRule_isAppliedInOrder() {
            PricingRule fiveOff = (ctx, b) -> b.addDiscount(usd(500));
            PriceCalculator calc =
                    new PriceCalculator(
                            List.of(new SubtotalRule(), fiveOff, new ShippingRule(SHIPPING)));

            PriceBreakdown b = calc.calculate(guest(List.of(shoe(10_200, 1)), null));

            assertThat(b.getDiscount()).isEqualTo(usd(500));
            assertThat(b.getShippingFee()).isEqualTo(usd(800)); // 102.00 - 5.00 < 100.00
            assertThat(b.getTotal()).isEqualTo(usd(10_500));
        }

        @Test
        void stackedDiscounts_areCappedAtSubtotal() {
            PricingRule huge = (ctx, b) -> b.addDiscount(usd(1_000_000));
            PriceCalculator calc = new PriceCalculator(List.of(new SubtotalRule(), huge));

            PriceBreakdown b = calc.calculate(guest(List.of(shoe(1_000, 1)), null));

            assertThat(b.getDiscount()).isEqualTo(usd(1_000));
            assertThat(b.getTotal()).isEqualTo(usd(0));
        }

        @Test
        void calculatorNeedsRules() {
            assertThatThrownBy(() -> new PriceCalculator(List.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Context {
        @Test
        void emptyCart_isRejected() {
            assertThatThrownBy(() -> guest(List.of(), null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void mixedCurrencies_areRejected() {
            PricedLine vnd =
                    new PricedLine(
                            UUID.randomUUID(),
                            SHOES,
                            Money.ofMinor(100_000, Currency.getInstance("VND")),
                            1,
                            false);

            assertThatThrownBy(() -> guest(List.of(shoe(1_000, 1), vnd), null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void line_quantityMustBePositive() {
            assertThatThrownBy(() -> shoe(1_000, 0)).isInstanceOf(IllegalArgumentException.class);
            assertThat(shoe(1_000, 3).lineTotal()).isEqualTo(usd(3_000));
        }
    }

    @Test
    void shippingPolicy_requiresOneCurrency() {
        assertThatThrownBy(
                        () ->
                                new ShippingPolicy(
                                        usd(100), Money.ofMinor(100, Currency.getInstance("VND"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void breakdownBuilder_isFluent_andPrintable() {
        PriceBreakdown b =
                new PriceBreakdown.Accumulator(USD)
                        .subtotal(usd(1_000))
                        .addDiscount(usd(100))
                        .shippingFee(usd(50))
                        .appliedPromoCode("X")
                        .build();

        assertThat(b.getTotal()).isEqualTo(usd(950));
        assertThat(b.getAppliedPromoCode()).isEqualTo("X");
        assertThat(b.toString()).contains("total=9.50 USD");
    }
}
