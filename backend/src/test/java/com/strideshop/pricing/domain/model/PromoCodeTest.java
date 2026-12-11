package com.strideshop.pricing.domain.model;

import static com.strideshop.pricing.domain.model.PricingFixtures.APPAREL;
import static com.strideshop.pricing.domain.model.PricingFixtures.NOW;
import static com.strideshop.pricing.domain.model.PricingFixtures.SHOES;
import static com.strideshop.pricing.domain.model.PricingFixtures.apparel;
import static com.strideshop.pricing.domain.model.PricingFixtures.excluded;
import static com.strideshop.pricing.domain.model.PricingFixtures.openRules;
import static com.strideshop.pricing.domain.model.PricingFixtures.rules;
import static com.strideshop.pricing.domain.model.PricingFixtures.shoe;
import static com.strideshop.pricing.domain.model.PricingFixtures.usd;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.common.domain.error.DomainException;

/** FR-PROMO-01..03, FR-CAT-10. */
class PromoCodeTest {

    private static String codeOf(Throwable e) {
        return ((DomainException) e).getCode();
    }

    @Nested
    class Creation {
        @Test
        void code_isNormalizedToUppercase() {
            PromoCode p = PromoCode.percentOff("  holiday10 ", 10, openRules());

            assertThat(p.getCode()).isEqualTo("HOLIDAY10");
            assertThat(p.getType()).isEqualTo(DiscountType.PERCENT);
            assertThat(p.getUsedCount()).isZero();
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "AB", "HAS SPACE", "WAY-TOO-LONG-CODE-123"})
        void invalidCode_isRejected(String code) {
            assertThatThrownBy(() -> PromoCode.percentOff(code, 10, openRules()))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 101, -5})
        void percent_mustBe1To100(int pct) {
            assertThatThrownBy(() -> PromoCode.percentOff("SALE10", pct, openRules()))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void fixedAmount_mustBePositive() {
            assertThatThrownBy(() -> PromoCode.amountOff("FLAT0", usd(0), openRules()))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void rules_validityAndUses() {
            assertThatThrownBy(() -> new PromoRules(NOW, NOW, 1, usd(0), Set.of()))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(
                            () ->
                                    new PromoRules(
                                            NOW, NOW.plus(Duration.ofDays(1)), 0, usd(0), Set.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Usability {
        @Test
        void beforeStart_isInvalid() {
            PromoCode p = PromoCode.percentOff("SOON10", 10, openRules());

            assertThatThrownBy(() -> p.checkUsable(NOW.minus(Duration.ofDays(2))))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("PROMO_CODE_INVALID"));
        }

        @Test
        void afterEnd_isExpired() {
            PromoCode p = PromoCode.percentOff("OLD10", 10, openRules());

            assertThatThrownBy(() -> p.checkUsable(NOW.plus(Duration.ofDays(30))))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("PROMO_CODE_EXPIRED"));
        }

        @Test
        void withinWindow_isUsable() {
            PromoCode.percentOff("OK10", 10, openRules()).checkUsable(NOW);
        }

        @Test
        void redeem_countsUses_andStopsAtMax() {
            PromoCode p = PromoCode.percentOff("TWICE", 10, rules(2, 0, Set.of()));

            p.redeem(NOW);
            p.redeem(NOW);

            assertThat(p.getUsedCount()).isEqualTo(2);
            assertThatThrownBy(() -> p.redeem(NOW))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("PROMO_CODE_EXHAUSTED"));
            assertThatThrownBy(() -> p.checkUsable(NOW))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo("PROMO_CODE_EXHAUSTED"));
            assertThat(p.getUsedCount()).isEqualTo(2);
        }

        @Test
        void redeem_expiredCode_isRejected() {
            PromoCode p = PromoCode.percentOff("OLD10", 10, openRules());

            assertThatThrownBy(() -> p.redeem(NOW.plus(Duration.ofDays(31))))
                    .isInstanceOf(DomainException.class);
            assertThat(p.getUsedCount()).isZero();
        }
    }

    @Nested
    class Eligibility {
        @Test
        void excludedProducts_areNeverEligible() {
            PromoCode p = PromoCode.percentOff("ALL10", 10, openRules());

            assertThat(p.appliesTo(shoe(100, 1))).isTrue();
            assertThat(p.appliesTo(excluded(100, 1))).isFalse();
        }

        @Test
        void categoryScope_limitsEligibleLines() {
            PromoCode p = PromoCode.percentOff("SHOES10", 10, rules(10, 0, Set.of(SHOES)));

            assertThat(p.appliesTo(shoe(100, 1))).isTrue();
            assertThat(p.appliesTo(apparel(100, 1))).isFalse();
            assertThat(p.getRules().categoryIds()).containsExactly(SHOES).doesNotContain(APPAREL);
        }
    }

    @Nested
    class DiscountAmount {
        // percent rounds half up to the minor unit
        @ParameterizedTest
        @CsvSource({
            "10, 10000, 1000",
            "15, 999, 150",
            "15, 990, 149",
            "33, 100, 33",
            "100, 5000, 5000"
        })
        void percentOff(int pct, long eligibleCents, long expectedCents) {
            PromoCode p = PromoCode.percentOff("PCT", pct, openRules());

            assertThat(p.discountFor(usd(eligibleCents))).isEqualTo(usd(expectedCents));
        }

        @Test
        void amountOff_isCappedAtEligibleAmount() {
            PromoCode p = PromoCode.amountOff("FLAT20", usd(2_000), openRules());

            assertThat(p.discountFor(usd(5_000))).isEqualTo(usd(2_000));
            assertThat(p.discountFor(usd(1_500))).isEqualTo(usd(1_500));
        }
    }

    @Test
    void edgeValues_areAccepted() {
        assertThat(PromoCode.percentOff("ONE", 1, openRules()).discountFor(usd(10_000)))
                .isEqualTo(usd(100));
        assertThat(rules(1, 0, Set.of()).maxUses()).isEqualTo(1);
    }
}
