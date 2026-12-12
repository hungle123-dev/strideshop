package com.strideshop.ordering.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Currency;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.PaymentProvider;

class FakePaymentGatewayTest {

    private final FakePaymentGateway gateway = new FakePaymentGateway();
    private final Money amount = Money.ofMinor(930_000, Currency.getInstance("VND"));

    @Test
    void sameOrder_sameIntent_likeStripeWithAnIdempotencyKey() {
        UUID order = UUID.fromString("0b9c6f5e-1111-4222-8333-944455556666");

        PaymentIntentView intent =
                gateway.createPaymentIntent(order, OrderNumber.of(2026, 1), amount);

        assertThat(intent.provider()).isEqualTo(PaymentProvider.FAKE);
        assertThat(intent.providerRef()).isEqualTo("pi_fake_0b9c6f5e111142228333944455556666");
        assertThat(intent.clientSecret())
                .isEqualTo("pi_fake_0b9c6f5e111142228333944455556666_secret_fake");
        assertThat(gateway.createPaymentIntent(order, OrderNumber.of(2026, 1), amount))
                .isEqualTo(intent);
        assertThat(intent.toString()).doesNotContain("secret");
    }

    @Test
    void retrieve_givesTheSameSecretBack_withoutStoringAnything() {
        UUID order = UUID.fromString("0b9c6f5e-1111-4222-8333-944455556666");
        PaymentIntentView created =
                gateway.createPaymentIntent(order, OrderNumber.of(2026, 1), amount);

        assertThat(gateway.retrievePaymentIntent(OrderNumber.of(2026, 1), created.providerRef()))
                .isEqualTo(created);
    }
}
