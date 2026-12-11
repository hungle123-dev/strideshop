package com.strideshop.ordering.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** FR-ORD-01: human-readable order number SS-YYYY-NNNNNN. */
class OrderNumberTest {

    @ParameterizedTest
    @CsvSource({
        "2026, 1, SS-2026-000001",
        "2026, 123, SS-2026-000123",
        "2027, 999999, SS-2027-999999"
    })
    void of_formatsYearAndZeroPaddedSequence(int year, long seq, String expected) {
        assertThat(OrderNumber.of(year, seq).value()).isEqualTo(expected);
    }

    @Test
    void parse_roundTrips() {
        OrderNumber n = OrderNumber.parse("SS-2026-000123");

        assertThat(n.year()).isEqualTo(2026);
        assertThat(n.sequence()).isEqualTo(123);
        assertThat(n).isEqualTo(OrderNumber.of(2026, 123));
        assertThat(n.toString()).isEqualTo("SS-2026-000123");
    }

    @Test
    void parse_acceptsLowercaseAndWhitespace() {
        assertThat(OrderNumber.parse("  ss-2026-000123 ")).isEqualTo(OrderNumber.of(2026, 123));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "SS-2026-123",
                "SS-26-000123",
                "XX-2026-000123",
                "SS-2026-0001234",
                "SS2026000123"
            })
    void parse_invalidFormat_isRejected(String raw) {
        assertThatThrownBy(() -> OrderNumber.parse(raw))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({"2026, 0", "2026, -1", "2026, 1000000", "1999, 1", "10000, 1"})
    void of_outOfRange_isRejected(int year, long seq) {
        assertThatThrownBy(() -> OrderNumber.of(year, seq))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sequenceZero_inText_isRejected() {
        assertThatThrownBy(() -> OrderNumber.parse("SS-2026-000000"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void of_acceptsRangeEdges_andRejectsJustOutside() {
        assertThat(OrderNumber.of(2000, 1).value()).isEqualTo("SS-2000-000001");
        assertThat(OrderNumber.of(9999, 999_999).value()).isEqualTo("SS-9999-999999");
        assertThatThrownBy(() -> OrderNumber.of(1999, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OrderNumber.of(2026, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
