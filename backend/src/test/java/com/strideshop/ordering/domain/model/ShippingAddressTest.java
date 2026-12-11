package com.strideshop.ordering.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ShippingAddressTest {

    private static ShippingAddress withPhone(String phone) {
        return new ShippingAddress(
                "Nguyen Van A", phone, "1 Le Loi", null, "Ben Nghe", "Quan 1", "Ho Chi Minh");
    }

    @Test
    void validAddress_isTrimmed_andOptionalFieldsBecomeEmpty() {
        ShippingAddress a =
                new ShippingAddress(
                        "  Nguyen Van A ",
                        "0901234567",
                        " 1 Le Loi ",
                        null,
                        null,
                        null,
                        " Ho Chi Minh ");

        assertThat(a.fullName()).isEqualTo("Nguyen Van A");
        assertThat(a.line1()).isEqualTo("1 Le Loi");
        assertThat(a.line2()).isEmpty();
        assertThat(a.ward()).isEmpty();
        assertThat(a.district()).isEmpty();
        assertThat(a.province()).isEqualTo("Ho Chi Minh");
    }

    @ParameterizedTest
    @CsvSource({
        "0901234567, 0901234567",
        "090 123 4567, 0901234567",
        "090.123.4567, 0901234567",
        "090-123-4567, 0901234567",
        "+84901234567, 0901234567",
        "84901234567, 0901234567",
        "02838123456, 02838123456"
    })
    void phone_isNormalized(String raw, String expected) {
        assertThat(withPhone(raw).phone()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12345", "1901234567", "090123456", "090123456789", "09012abc67"})
    void invalidPhone_isRejected(String raw) {
        assertThatThrownBy(() -> withPhone(raw)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource(
            value = {
                "'', 0901234567, 1 Le Loi, HCM",
                "Name, 0901234567, ' ', HCM",
                "Name, 0901234567, 1 Le Loi, ''"
            })
    void requiredFields_mustNotBeBlank(String name, String phone, String line1, String province) {
        assertThatThrownBy(
                        () -> new ShippingAddress(name, phone, line1, null, null, null, province))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requiredFields_mustNotBeNull() {
        assertThatThrownBy(
                        () -> new ShippingAddress(null, "0901234567", "1", null, null, null, "HCM"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tooLongField_isRejected() {
        String longName = "x".repeat(101);

        assertThatThrownBy(
                        () ->
                                new ShippingAddress(
                                        longName, "0901234567", "1", null, null, null, "HCM"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Personal data must not leak into logs: toString only shows the province. */
    @Test
    void toString_hidesPersonalData() {
        String text = withPhone("0901234567").toString();

        assertThat(text).contains("Ho Chi Minh").doesNotContain("Nguyen", "0901234567", "Le Loi");
    }

    @Test
    void optionalField_ofExactly100Chars_isAccepted_101IsNot() {
        String ward = "w".repeat(100);

        assertThat(
                        new ShippingAddress("A", "0901234567", "1 Le Loi", null, ward, null, "HCM")
                                .ward())
                .hasSize(100);
        assertThatThrownBy(
                        () ->
                                new ShippingAddress(
                                        "A",
                                        "0901234567",
                                        "1 Le Loi",
                                        null,
                                        ward + "w",
                                        null,
                                        "HCM"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
