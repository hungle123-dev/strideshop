package com.strideshop.ordering.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** D-8: the confirmation goes to the log, without the full email address. */
class LoggingOrderNotificationAdapterTest {

    @Test
    void mask_keepsTheFirstLetterAndTheDomain() {
        assertThat(LoggingOrderNotificationAdapter.mask("guest@example.com"))
                .isEqualTo("g***@example.com");
    }

    @Test
    void mask_shortLocalPart_hidesItAll() {
        assertThat(LoggingOrderNotificationAdapter.mask("a@example.com"))
                .isEqualTo("***@example.com");
    }
}
