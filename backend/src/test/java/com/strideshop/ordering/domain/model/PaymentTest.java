package com.strideshop.ordering.domain.model;

import static com.strideshop.ordering.domain.model.OrderFixtures.NOW;
import static com.strideshop.ordering.domain.model.OrderFixtures.usd;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.ordering.domain.exception.InvalidPaymentTransitionException;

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

    // docs/03 §4.2: PENDING → SUCCEEDED → REFUNDED

    @Test
    void markSucceeded_fromPending_stampsTheTime() {
        Payment payment = pending();

        payment.markSucceeded(NOW.plusSeconds(60));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getUpdatedAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(payment.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void markSucceeded_twice_isRefused() {
        Payment payment = pending();
        payment.markSucceeded(NOW);

        assertThatThrownBy(() -> payment.markSucceeded(NOW))
                .isInstanceOf(InvalidPaymentTransitionException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_INVALID_TRANSITION")
                .hasFieldOrPropertyWithValue("from", PaymentStatus.SUCCEEDED)
                .hasFieldOrPropertyWithValue("to", PaymentStatus.SUCCEEDED);
    }

    @Test
    void markRefunded_afterSucceeded_once() {
        Payment payment = pending();
        payment.markSucceeded(NOW);

        payment.markRefunded(NOW.plusSeconds(5));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment.getUpdatedAt()).isEqualTo(NOW.plusSeconds(5));
        // BD-16: at most one refund per payment
        assertThatThrownBy(() -> payment.markRefunded(NOW))
                .isInstanceOf(InvalidPaymentTransitionException.class);
    }

    @Test
    void markRefunded_beforeAnyMoneyCameIn_isRefused() {
        Payment payment = pending();

        assertThatThrownBy(() -> payment.markRefunded(NOW))
                .isInstanceOf(InvalidPaymentTransitionException.class)
                .hasFieldOrPropertyWithValue("from", PaymentStatus.PENDING)
                .hasFieldOrPropertyWithValue("to", PaymentStatus.REFUNDED);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(payment.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void transitionsNeedATime() {
        assertThatThrownBy(() -> pending().markSucceeded(null)).hasMessageContaining("now");
    }

    private static Payment pending() {
        return Payment.start(ORDER, PaymentProvider.STRIPE, "pi_1", usd(23_500), NOW);
    }
}
