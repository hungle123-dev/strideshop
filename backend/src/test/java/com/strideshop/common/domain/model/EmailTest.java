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
        Email email = new Email("  Guest.User@Example.COM ");

        assertThat(email.value()).isEqualTo("guest.user@example.com");
    }

    @Test
    void equalAfterNormalization() {
        assertThat(new Email("A@B.CO")).isEqualTo(new Email("a@b.co"));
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
        assertThatThrownBy(() -> new Email(raw)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tooLong_isRejected() {
        String local = "a".repeat(250);

        assertThatThrownBy(() -> new Email(local + "@x.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void null_isRejected() {
        assertThatThrownBy(() -> new Email(null)).isInstanceOf(IllegalArgumentException.class);
    }

    /** toString is masked so an email never leaks into logs by accident (docs/11 §1). */
    @ParameterizedTest
    @CsvSource({"guest.user@example.com, g***@example.com", "a@b.co, a***@b.co"})
    void toString_isMasked(String raw, String masked) {
        assertThat(new Email(raw).toString()).isEqualTo(masked);
    }

    @Test
    void exactly254Chars_isAccepted_255IsNot() {
        String local = "a".repeat(64);
        String domain = "b".repeat(254 - 64 - 1 - 4) + ".com";

        assertThat(new Email(local + "@" + domain).value()).hasSize(254);
        assertThatThrownBy(() -> new Email(local + "@b" + domain))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
