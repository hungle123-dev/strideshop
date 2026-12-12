package com.strideshop.ordering.domain.model;

import static com.strideshop.ordering.domain.model.OrderFixtures.NOW;
import static com.strideshop.ordering.domain.model.OrderFixtures.usd;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class PaymentTest {

    private static final UUID ORDER = UUID.randomUUID();

    @Test
    void start_isPendingForTheGivenAmount() {
        Payment payment =
                Payment.start(ORDER, PaymentProvider.STRIPE, " pi_123 ", usd(23_500), NOW);

        assertThat(payment.getId()).isNotNull();
        assertThat(payment.getOrderId()).isEqualTo(ORDER);
        assertThat(payment.getProvider()).isEqualTo(PaymentProvider.STRIPE);
        assertThat(payment.getProviderRef()).isEqualTo("pi_123");
        assertThat(payment.getAmount()).isEqualTo(usd(23_500));
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(payment.getCreatedAt()).isEqualTo(NOW);
        assertThat(payment.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void eachPaymentHasItsOwnId() {
        assertThat(Payment.start(ORDER, PaymentProvider.FAKE, "pi_1", usd(1), NOW).getId())
                .isNotEqualTo(
                        Payment.start(ORDER, PaymentProvider.FAKE, "pi_1", usd(1), NOW).getId());
    }

    @Test
    void amountMustBePositive() {
        // Money itself cannot be negative, so zero is the only case left to refuse.
        assertThatThrownBy(() -> Payment.start(ORDER, PaymentProvider.STRIPE, "pi_1", usd(0), NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("amount");
    }

    @Test
    void requiredFields() {
        assertThatThrownBy(() -> Payment.start(null, PaymentProvider.STRIPE, "pi", usd(1), NOW))
                .hasMessageContaining("orderId");
        assertThatThrownBy(() -> Payment.start(ORDER, null, "pi", usd(1), NOW))
                .hasMessageContaining("provider");
        assertThatThrownBy(() -> Payment.start(ORDER, PaymentProvider.STRIPE, " ", usd(1), NOW))
                .hasMessageContaining("providerRef");
        assertThatThrownBy(() -> Payment.start(ORDER, PaymentProvider.STRIPE, "pi", null, NOW))
                .hasMessageContaining("amount");
        assertThatThrownBy(() -> Payment.start(ORDER, PaymentProvider.STRIPE, "pi", usd(1), null))
                .hasMessageContaining("now");
    }
}
