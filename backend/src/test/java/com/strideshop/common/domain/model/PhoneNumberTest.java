package com.strideshop.common.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumberTest {

    @ParameterizedTest
    @CsvSource({
        "0901234567, 0901234567",
        "090 123 4567, 0901234567",
        "090.123.4567, 0901234567",
        "(090) 123-4567, 0901234567",
        "+84 90 123 4567, 0901234567",
        "84901234567, 0901234567",
        "02812345678, 02812345678"
    })
    void normalisesToTheDomesticForm(String raw, String expected) {
        assertThat(new PhoneNumber(raw).value()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"090123456", "090123456789", "1901234567", "09012345ab", "8490123"})
    void refusesAnythingButTenOrElevenDigitsFromZero(String raw) {
        assertThatThrownBy(() -> new PhoneNumber(raw))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Phone must be a Vietnamese number with 10-11 digits");
    }

    @org.junit.jupiter.api.Test
    void toString_hidesAllButTheLastDigits() {
        assertThat(new PhoneNumber("0901234567")).hasToString("***567");
    }
}
