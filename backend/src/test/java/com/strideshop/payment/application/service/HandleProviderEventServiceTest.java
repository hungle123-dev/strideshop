package com.strideshop.payment.application.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.domain.model.PaymentConfirmation;

/** ORD-06; FR-CHK-07, BD-11, BD-14. */
class HandleProviderEventServiceTest {

    private static final String REF = "pi_3Abc";

    private final PaymentRecorder recorder = mock(PaymentRecorder.class);
    private final LatePaymentRefunder refunder = mock(LatePaymentRefunder.class);
    private final HandleProviderEventService service =
            new HandleProviderEventService(recorder, refunder);

    private static ProviderEventCommand event(ProviderEventCommand.Kind kind) {
        return new ProviderEventCommand("evt_1", "payment_intent.x", kind, REF, "card_declined");
    }

    @Test
    void failed_onlyLogs_theCustomerRetriesOnTheSameAttempt() {
        service.handle(event(ProviderEventCommand.Kind.FAILED));

        verifyNoInteractions(recorder, refunder);
    }

    @Test
    void succeeded_isConfirmed() {
        ProviderEventCommand command = event(ProviderEventCommand.Kind.SUCCEEDED);
        when(recorder.confirm(REF, command)).thenReturn(PaymentConfirmation.PAID);

        service.handle(command);

        verifyNoInteractions(refunder);
    }

    @Test
    void succeededForAPaymentNoLongerAccepted_isRefunded() {
        ProviderEventCommand command = event(ProviderEventCommand.Kind.SUCCEEDED);
        when(recorder.confirm(REF, command)).thenReturn(PaymentConfirmation.REFUND_REQUIRED);

        service.handle(command);

        verify(refunder).refund(REF);
    }

    @Test
    void duplicate_doesNothingMore() {
        ProviderEventCommand command = event(ProviderEventCommand.Kind.SUCCEEDED);
        when(recorder.confirm(REF, command)).thenReturn(PaymentConfirmation.ALREADY_CONFIRMED);

        service.handle(command);

        verifyNoInteractions(refunder);
    }
}
