package com.strideshop.ordering.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.ordering.infrastructure.adapter.FakePaymentGateway;
import com.strideshop.ordering.infrastructure.adapter.StripePaymentGateway;

/** M3 plan D-4: no Stripe key → fake gateway, so local runs and CI need no Stripe account. */
class PaymentConfigurationTest {

    private final PaymentConfiguration configuration = new PaymentConfiguration();

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void noKey_usesTheFakeGateway(String key) {
        PaymentProperties properties = new PaymentProperties();
        properties.getStripe().setSecretKey(key);

        assertThat(configuration.paymentGateway(properties)).isInstanceOf(FakePaymentGateway.class);
    }

    @Test
    void aKey_usesStripe() {
        PaymentProperties properties = new PaymentProperties();
        properties.getStripe().setSecretKey("sk_test_123");

        assertThat(configuration.paymentGateway(properties))
                .isInstanceOf(StripePaymentGateway.class);
    }
}
