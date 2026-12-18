package com.strideshop.ordering.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.ordering.domain.model.OrderStatus;

/** REV-07 U-6: what a staff member types when a customer calls. */
class StaffOrderFilterTest {

    @ParameterizedTest
    @ValueSource(strings = {"SS-2026-000123", " ss-2026-000123 "})
    void orderNumber_matchesThatOrder(String typed) {
        StaffOrderFilter filter = StaffOrderFilter.of(OrderStatus.PAID, null, null, typed);

        assertThat(filter.orderNumber()).isEqualTo("SS-2026-000123");
        assertThat(filter.status()).isEqualTo(OrderStatus.PAID);
        assertThat(filter.email()).isNull();
        assertThat(filter.phone()).isNull();
        assertThat(filter.unmatched()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Lan@Example.com", "  lan@example.com"})
    void email_isMatchedAsStored(String typed) {
        assertThat(StaffOrderFilter.of(null, null, null, typed).email())
                .isEqualTo("lan@example.com");
    }

    /** Orders keep the number in the domestic form (+84 90… → 090…). */
    @ParameterizedTest
    @ValueSource(strings = {"0901234567", "+84 90 123 4567"})
    void phone_isMatchedInTheFormOrdersKeep(String typed) {
        assertThat(StaffOrderFilter.of(null, null, null, typed).phone()).isEqualTo("0901234567");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Nguyen Van A", "12", "SS-2026"})
    void anythingElse_matchesNoOrder(String typed) {
        StaffOrderFilter filter = StaffOrderFilter.of(null, null, null, typed);

        assertThat(filter.unmatched()).isTrue();
        assertThat(filter.orderNumber()).isNull();
        assertThat(filter.email()).isNull();
        assertThat(filter.phone()).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void nothingTyped_filtersNothing(String typed) {
        assertThat(StaffOrderFilter.of(null, null, null, typed))
                .isEqualTo(new StaffOrderFilter(null, null, null));
    }
}
