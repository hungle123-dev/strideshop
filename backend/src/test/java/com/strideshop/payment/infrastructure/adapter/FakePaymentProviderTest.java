package com.strideshop.payment.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Currency;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.common.domain.model.Money;
import com.strideshop.payment.application.dto.ProviderAttemptRequest;
import com.strideshop.payment.application.dto.ProviderAttemptView;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.PaymentProvider;

class FakePaymentProviderTest {

    private static final String NUMBER = "SS-2026-000001";
    private static final String KEY = "0b9c6f5e-1111-4222-8333-944455556666-1";

    private final FakePaymentProvider gateway = new FakePaymentProvider();
    private final ProviderAttemptRequest request =
            new ProviderAttemptRequest(
                    KEY,
                    UUID.randomUUID(),
                    NUMBER,
                    Money.ofMinor(930_000, Currency.getInstance("VND")));

    @Test
    void isTheFakeProvider() {
        assertThat(gateway.provider()).isEqualTo(PaymentProvider.FAKE);
    }

    @Test
    void sameKey_sameAttempt_likeStripeWithAnIdempotencyKey() {
        ProviderAttemptView attempt = gateway.createAttempt(request);

        assertThat(attempt.provider()).isEqualTo(PaymentProvider.FAKE);
        assertThat(attempt.providerRef()).isEqualTo("pi_fake_0b9c6f5e1111422283339444555566661");
        assertThat(attempt.clientSecret())
                .isEqualTo("pi_fake_0b9c6f5e1111422283339444555566661_secret_fake");
        assertThat(gateway.createAttempt(request)).isEqualTo(attempt);
        assertThat(attempt.toString()).doesNotContain("secret");
    }

    @Test
    void resume_givesTheSameSecretBack_withoutStoringAnything() {
        ProviderAttemptView created = gateway.createAttempt(request);

        assertThat(gateway.resumeAttempt(NUMBER, created.providerRef())).isEqualTo(created);
    }

    @Test
    void newAttempt_isOpen_andCanBeCanceledOnce() {
        assertThat(gateway.status(NUMBER, "pi_fake_a")).isEqualTo(ProviderPaymentStatus.OPEN);

        assertThat(gateway.cancel(NUMBER, "pi_fake_a")).isEqualTo(ProviderPaymentStatus.CANCELED);
        assertThat(gateway.status(NUMBER, "pi_fake_a")).isEqualTo(ProviderPaymentStatus.CANCELED);
        assertThat(gateway.cancel(NUMBER, "pi_fake_a")).isEqualTo(ProviderPaymentStatus.CANCELED);
    }

    @Test
    void openAttemptSetByATest_canBeCanceled() {
        gateway.setStatus("pi_fake_open", ProviderPaymentStatus.OPEN);

        assertThat(gateway.cancel(NUMBER, "pi_fake_open"))
                .isEqualTo(ProviderPaymentStatus.CANCELED);
    }

    @Test
    void paidOrProcessingAttempt_cannotBeCanceled_likeStripe() {
        gateway.setStatus("pi_fake_paid", ProviderPaymentStatus.SUCCEEDED);
        gateway.setStatus("pi_fake_busy", ProviderPaymentStatus.PROCESSING);

        assertThat(gateway.cancel(NUMBER, "pi_fake_paid"))
                .isEqualTo(ProviderPaymentStatus.SUCCEEDED);
        assertThat(gateway.cancel(NUMBER, "pi_fake_busy"))
                .isEqualTo(ProviderPaymentStatus.PROCESSING);
    }

    @Test
    void refund_movesNoMoney_andCountsEveryCall() {
        assertThat(gateway.refundsOf("pi_fake_paid")).isZero();

        assertThatCode(() -> gateway.refund(NUMBER, "pi_fake_paid")).doesNotThrowAnyException();
        gateway.refund(NUMBER, "pi_fake_paid");

        assertThat(gateway.refundsOf("pi_fake_paid")).isEqualTo(2);
        assertThat(gateway.refundsOf("pi_other")).isZero();
    }

    /** ORD-09: a test makes the provider fail like Stripe not answering, then recover. */
    @Test
    void failingRefunds_throwUnavailable_andAreNotCounted_untilTurnedOff() {
        gateway.failRefunds(true);

        assertThatThrownBy(() -> gateway.refund(NUMBER, "pi_fake_paid"))
                .isInstanceOf(PaymentProviderUnavailableException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_PROVIDER_UNAVAILABLE");
        assertThat(gateway.refundsOf("pi_fake_paid")).isZero();

        gateway.failRefunds(false);
        gateway.refund(NUMBER, "pi_fake_paid");
        assertThat(gateway.refundsOf("pi_fake_paid")).isOne();
    }
}
