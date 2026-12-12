package com.strideshop.common.domain.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StringUtilsTest {

    @ParameterizedTest
    @CsvSource({
        "Mesa Classic Shoes, mesa-classic-shoes",
        "'  AEROLITE   Evo SL 2  ', aerolite-evo-sl-2",
        "Giày chạy bộ Đường phố, giay-chay-bo-duong-pho",
        "X-9 Court Pro (SQ)!, x-9-court-pro-sq",
        "!!!, ''"
    })
    void toSlug(String value, String expected) {
        assertThat(StringUtils.toSlug(value)).isEqualTo(expected);
    }

    @Test
    void isBlank_andTrimToNull() {
        assertThat(StringUtils.isBlank(null)).isTrue();
        assertThat(StringUtils.isBlank(" ")).isTrue();
        assertThat(StringUtils.isBlank("a")).isFalse();
        assertThat(StringUtils.trimToNull("  ")).isNull();
        assertThat(StringUtils.trimToNull(" a ")).isEqualTo("a");
    }

    @Test
    void preconditions_returnValue_orThrowWithFieldName() {
        assertThat(Preconditions.requireNonNull("x", "field")).isEqualTo("x");
        assertThat(Preconditions.requireNotBlank("x", "field")).isEqualTo("x");
        assertThatThrownBy(() -> Preconditions.requireNonNull(null, "field"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("field must not be null");
        assertThatThrownBy(() -> Preconditions.requireNotBlank(" ", "field"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("field must not be blank");
    }
}
