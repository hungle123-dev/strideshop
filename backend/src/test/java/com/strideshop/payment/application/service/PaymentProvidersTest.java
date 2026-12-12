package com.strideshop.payment.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentAttempt;
import com.strideshop.payment.domain.model.PaymentProvider;

class PaymentProvidersTest {

    private final PaymentProviderPort fake = mock(PaymentProviderPort.class);
    private final PaymentProviders providers = new PaymentProviders(fake);

    @Test
    void newAttempts_goToTheConfiguredProvider() {
        assertThat(providers.forNewAttempt()).isSameAs(fake);
    }

    @Test
    void anAttempt_isAskedAtTheProviderThatCreatedIt() {
        when(fake.provider()).thenReturn(PaymentProvider.FAKE);
        PaymentAttempt attempt =
                PaymentFixtures.withOpenAttempt("pi_fake_1").getAttempts().getFirst();

        assertThat(providers.serves(attempt)).isTrue();
        assertThat(providers.forAttempt(attempt)).isSameAs(fake);
    }

    @Test
    void anAttemptFromAnotherProvider_cannotBeAsked() {
        when(fake.provider()).thenReturn(PaymentProvider.FAKE);
        Payment payment = PaymentFixtures.awaiting();
        PaymentAttempt stripe =
                payment.recordAttempt(PaymentProvider.STRIPE, "pi_3Real", PaymentFixtures.NOW);

        assertThat(providers.serves(stripe)).isFalse();
        assertThatThrownBy(() -> providers.forAttempt(stripe))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("pi_3Real")
                .hasMessageContaining("STRIPE")
                .hasMessageContaining("FAKE");
    }
}
