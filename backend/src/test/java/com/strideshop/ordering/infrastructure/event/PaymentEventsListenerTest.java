package com.strideshop.ordering.infrastructure.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.ordering.application.port.driving.MarkOrderPaidUseCase;
import com.strideshop.payment.domain.event.PaymentSucceededEvent;

/** ADR-0012: a successful payment marks its order paid. */
class PaymentEventsListenerTest {

    private final MarkOrderPaidUseCase markOrderPaid = mock(MarkOrderPaidUseCase.class);
    private final PaymentEventsListener listener = new PaymentEventsListener(markOrderPaid);

    @Test
    void succeeded_marksTheOrderPaid_withTheAttemptRef() {
        UUID order = UUID.randomUUID();

        listener.onSucceeded(
                PaymentSucceededEvent.of(
                        UUID.randomUUID(),
                        order,
                        "pi_3Paid",
                        Instant.parse("2026-12-12T10:05:00Z")));

        verify(markOrderPaid).markPaid(order, "pi_3Paid");
    }
}
