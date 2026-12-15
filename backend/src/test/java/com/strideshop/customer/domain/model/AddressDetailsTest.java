package com.strideshop.customer.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AddressDetailsTest {

    @Test
    void trims_normalisesThePhone_andTurnsMissingOptionalFieldsIntoEmpty() {
        AddressDetails d =
                new AddressDetails(
                        " An ", "+84 90 123 4567", " 1 Le Loi ", null, null, " ", "Ha Noi");

        assertThat(d.fullName()).isEqualTo("An");
        assertThat(d.phone()).isEqualTo("0901234567");
        assertThat(d.line1()).isEqualTo("1 Le Loi");
        assertThat(d.line2()).isEmpty();
        assertThat(d.ward()).isEmpty();
        assertThat(d.district()).isEmpty();
        assertThat(d.province()).isEqualTo("Ha Noi");
    }

    @Test
    void requiredFields_mustNotBeBlank() {
        assertThatThrownBy(() -> new AddressDetails(" ", "0901234567", "x", "", "", "", "HN"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AddressDetails("An", "0901234567", null, "", "", "", "HN"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AddressDetails("An", "0901234567", "x", "", "", "", ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AddressDetails("An", "12", "x", "", "", "", "HN"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void everyField_holdsAtMost100Characters() {
        String max = "a".repeat(100);
        String over = "a".repeat(101);

        assertThat(new AddressDetails(max, "0901234567", max, max, max, max, max).line2())
                .hasSize(100);
        assertThatThrownBy(() -> new AddressDetails("An", "0901234567", "x", over, "", "", "HN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("line2");
    }

    @Test
    void toString_hidesPersonalData() {
        AddressDetails d =
                new AddressDetails("Nguyen An", "0901234567", "1 Le Loi", "", "", "", "Ha Noi");

        assertThat(d.toString())
                .contains("Ha Noi")
                .doesNotContain("Nguyen", "0901234567", "Le Loi");
    }
}
