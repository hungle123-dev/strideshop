package com.strideshop.common.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Currency;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {

    private static final Currency VND = Currency.getInstance("VND");
    private static final Currency USD = Currency.getInstance("USD");

    @Nested
    class Creation {
        @Test
        void ofMinor_keepsAmountAndCurrency() {
            Money m = Money.ofMinor(150_000, VND);

            assertThat(m.amountMinor()).isEqualTo(150_000);
            assertThat(m.currency()).isEqualTo(VND);
        }

        @Test
        void negativeAmount_isRejected() {
            assertThatThrownBy(() -> Money.ofMinor(-1, VND))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("negative");
        }

        @Test
        void nullCurrency_isRejected() {
            assertThatThrownBy(() -> Money.ofMinor(1, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void zero_isZero() {
            assertThat(Money.zero(USD).isZero()).isTrue();
            assertThat(Money.ofMinor(1, USD).isZero()).isFalse();
        }

        @Test
        void equalByValue() {
            assertThat(Money.ofMinor(100, USD)).isEqualTo(Money.ofMinor(100, USD));
            assertThat(Money.ofMinor(100, USD)).isNotEqualTo(Money.ofMinor(100, VND));
        }
    }

    @Nested
    class Arithmetic {
        @Test
        void plus_addsAmounts() {
            assertThat(Money.ofMinor(100, USD).plus(Money.ofMinor(250, USD)))
                    .isEqualTo(Money.ofMinor(350, USD));
        }

        @Test
        void minus_subtractsAmounts() {
            assertThat(Money.ofMinor(300, USD).minus(Money.ofMinor(100, USD)))
                    .isEqualTo(Money.ofMinor(200, USD));
        }

        @Test
        void minus_belowZero_isRejected() {
            assertThatThrownBy(() -> Money.ofMinor(100, USD).minus(Money.ofMinor(101, USD)))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void times_multipliesByQuantity() {
            assertThat(Money.ofMinor(1_500, USD).times(3)).isEqualTo(Money.ofMinor(4_500, USD));
        }

        @Test
        void times_negativeFactor_isRejected() {
            assertThatThrownBy(() -> Money.ofMinor(1, USD).times(-1))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void differentCurrencies_cannotBeCombined() {
            Money usd = Money.ofMinor(100, USD);
            Money vnd = Money.ofMinor(100, VND);

            assertThatThrownBy(() -> usd.plus(vnd))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("currency");
            assertThatThrownBy(() -> usd.minus(vnd)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> usd.compareTo(vnd))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void overflow_isDetected() {
            Money huge = Money.ofMinor(Long.MAX_VALUE, USD);

            assertThatThrownBy(() -> huge.plus(Money.ofMinor(1, USD)))
                    .isInstanceOf(ArithmeticException.class);
            assertThatThrownBy(() -> huge.times(2)).isInstanceOf(ArithmeticException.class);
        }
    }

    @Nested
    class Comparison {
        @Test
        void compare() {
            Money small = Money.ofMinor(100, USD);
            Money big = Money.ofMinor(200, USD);

            assertThat(small.isLessThan(big)).isTrue();
            assertThat(big.isGreaterThan(small)).isTrue();
            assertThat(small.isGreaterThan(small)).isFalse();
            assertThat(small.compareTo(Money.ofMinor(100, USD))).isZero();
        }
    }

    @Nested
    class DiscountPercent {
        // FR-CAT-08: % = round((list - sale) / list * 100)
        @ParameterizedTest
        @CsvSource({
            "110, 66, 40",
            "110, 88, 20",
            "150, 105, 30",
            "130, 39, 70",
            "300, 299, 0",
            "3, 2, 33"
        })
        void discountPercentFrom(long list, long sale, int expected) {
            Money listPrice = Money.ofMinor(list, USD);
            Money salePrice = Money.ofMinor(sale, USD);

            assertThat(salePrice.discountPercentFrom(listPrice)).isEqualTo(expected);
        }

        @Test
        void halfRoundsUp() {
            // (200 - 199) / 200 = 0.5% -> rounds to 1
            assertThat(Money.ofMinor(199, USD).discountPercentFrom(Money.ofMinor(200, USD)))
                    .isEqualTo(1);
        }

        @Test
        void fromZeroList_isRejected() {
            assertThatThrownBy(() -> Money.zero(USD).discountPercentFrom(Money.zero(USD)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void toString_isReadable() {
        assertThat(Money.ofMinor(1_999, USD).toString()).isEqualTo("19.99 USD");
        assertThat(Money.ofMinor(1_500_000, VND).toString()).isEqualTo("1500000 VND");
    }

    /** Edge cases found by mutation testing (QA-01). */
    @Nested
    class Boundaries {
        private final java.util.Currency usd = java.util.Currency.getInstance("USD");

        @Test
        void times_zeroIsAllowed_negativeIsNot() {
            Money m = Money.ofMinor(500, usd);

            assertThat(m.times(0).isZero()).isTrue();
            assertThatThrownBy(() -> m.times(-1)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void discountPercentFrom_priceAboveList_isRejected() {
            Money list = Money.ofMinor(1_000, usd);

            assertThat(Money.ofMinor(1_000, usd).discountPercentFrom(list)).isZero();
            assertThatThrownBy(() -> Money.ofMinor(1_001, usd).discountPercentFrom(list))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void discountPercentFrom_requiresSameCurrency() {
            Money sale = Money.ofMinor(500, usd);
            Money listInEur = Money.ofMinor(1_000, java.util.Currency.getInstance("EUR"));

            assertThatThrownBy(() -> sale.discountPercentFrom(listInEur))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
