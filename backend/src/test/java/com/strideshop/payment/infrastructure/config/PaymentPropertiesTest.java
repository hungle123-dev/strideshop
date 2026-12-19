package com.strideshop.payment.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/** PAY-01 (TD-15): the longest one Stripe call can take, retries included. */
class PaymentPropertiesTest {

    @Test
    void defaults_waitAtMost22AndAHalfSeconds() {
        // 2 × (3 s nối + 8 s đọc) + 0,5 s chờ trước lần thử lại
        assertThat(new PaymentProperties.Stripe().worstCallTime())
                .isEqualTo(Duration.ofMillis(22_500));
    }

    @Test
    void noRetry_isOneCall() {
        PaymentProperties.Stripe stripe = new PaymentProperties.Stripe();
        stripe.setMaxNetworkRetries(0);

        assertThat(stripe.worstCallTime()).isEqualTo(Duration.ofSeconds(11));
    }

    @Test
    void retryDelays_doubleUpToFiveSeconds() {
        PaymentProperties.Stripe stripe = new PaymentProperties.Stripe();
        stripe.setConnectTimeout(Duration.ofSeconds(1));
        stripe.setReadTimeout(Duration.ofSeconds(1));
        stripe.setMaxNetworkRetries(6);

        // 7 × 2 s + (0,5 + 1 + 2 + 4 + 5 + 5) s
        assertThat(stripe.worstCallTime()).isEqualTo(Duration.ofMillis(14_000 + 17_500));
    }
}
