package com.strideshop.common.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class EmailTest {

    @Test
    void normalizesCaseAndWhitespace() {
        Email email = Email.of("  Guest.User@Example.COM ");

        assertThat(email.value()).isEqualTo("guest.user@example.com");
    }

    @Test
    void equalAfterNormalization() {
        assertThat(Email.of("A@B.CO")).isEqualTo(Email.of("a@b.co"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "   ",
                "plainaddress",
                "@example.com",
                "user@",
                "user@example",
                "a b@c.com"
            })
    void invalidFormat_isRejected(String raw) {
        assertThatThrownBy(() -> Email.of(raw)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tooLong_isRejected() {
        String local = "a".repeat(250);

        assertThatThrownBy(() -> Email.of(local + "@x.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void null_isRejected() {
        assertThatThrownBy(() -> Email.of(null)).isInstanceOf(IllegalArgumentException.class);
    }

    /** toString is masked so an email never leaks into logs by accident (docs/11 §1). */
    @ParameterizedTest
    @CsvSource({"guest.user@example.com, g***@example.com", "a@b.co, a***@b.co"})
    void toString_isMasked(String raw, String masked) {
        assertThat(Email.of(raw).toString()).isEqualTo(masked);
    }

    @Test
    void exactly254Chars_isAccepted_255IsNot() {
        String local = "a".repeat(64);
        String domain = "b".repeat(254 - 64 - 1 - 4) + ".com";

        assertThat(Email.of(local + "@" + domain).value()).hasSize(254);
        assertThatThrownBy(() -> Email.of(local + "@b" + domain))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
