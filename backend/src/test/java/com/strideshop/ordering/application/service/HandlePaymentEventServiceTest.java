package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.strideshop.ordering.application.dto.PaymentEventCommand;
import com.strideshop.ordering.application.port.driven.PaymentGatewayPort;
import com.strideshop.ordering.application.service.CardPaymentRecorder.Outcome;
import com.strideshop.ordering.application.service.CardPaymentRecorder.PaymentConfirmation;
import com.strideshop.ordering.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.ordering.domain.model.OrderNumber;

/** ORD-06: which event leads where, and the refund call sitting between two transactions. */
class HandlePaymentEventServiceTest {

    private static final OrderNumber NUMBER = OrderNumber.of(2026, 8);
    private static final PaymentEventCommand SUCCEEDED =
            new PaymentEventCommand(
                    "evt_1",
                    "payment_intent.succeeded",
                    PaymentEventCommand.Kind.SUCCEEDED,
                    "pi_1",
                    null);

    private CardPaymentRecorder recorder;
    private PaymentGatewayPort gateway;
    private HandlePaymentEventService service;

    @BeforeEach
    void setUp() {
        recorder = mock(CardPaymentRecorder.class);
        gateway = mock(PaymentGatewayPort.class);
        service = new HandlePaymentEventService(recorder, gateway);
    }

    @Test
    void failedPayment_onlyLogs_theOrderKeepsWaiting() {
        // BD-14: the customer retries on the same PaymentIntent
        service.handle(
                new PaymentEventCommand(
                        "evt_2",
                        "payment_intent.payment_failed",
                        PaymentEventCommand.Kind.FAILED,
                        "pi_1",
                        "card_declined"));

        verifyNoInteractions(recorder, gateway);
    }

    @Test
    void succeeded_onAPendingOrder_isRecorded_withoutCallingTheGateway() {
        when(recorder.confirm("evt_1", "payment_intent.succeeded", "pi_1"))
                .thenReturn(new PaymentConfirmation(Outcome.PAID, NUMBER));

        service.handle(SUCCEEDED);

        verifyNoInteractions(gateway);
        verify(recorder, never()).recordRefund(any());
    }

    @Test
    void alreadyProcessed_doesNothingMore() {
        when(recorder.confirm(any(), any(), any()))
                .thenReturn(new PaymentConfirmation(Outcome.ALREADY_PROCESSED, NUMBER));

        service.handle(SUCCEEDED);

        verifyNoInteractions(gateway);
        verify(recorder, never()).recordRefund(any());
    }

    @Test
    void latePayment_isRefundedAtTheGateway_thenRecorded() {
        when(recorder.confirm(any(), any(), any()))
                .thenReturn(new PaymentConfirmation(Outcome.REFUND_REQUIRED, NUMBER));

        service.handle(SUCCEEDED);

        InOrder order = inOrder(gateway, recorder);
        order.verify(gateway).refundPaymentIntent(NUMBER, "pi_1");
        order.verify(recorder).recordRefund("pi_1");
    }

    @Test
    void refundFails_isNotRecorded_andPropagates_soTheGatewayRetries() {
        when(recorder.confirm(any(), any(), any()))
                .thenReturn(new PaymentConfirmation(Outcome.REFUND_REQUIRED, NUMBER));
        PaymentProviderUnavailableException down =
                new PaymentProviderUnavailableException(NUMBER.value(), new RuntimeException());
        doThrow(down).when(gateway).refundPaymentIntent(NUMBER, "pi_1");

        assertThatThrownBy(() -> service.handle(SUCCEEDED)).isSameAs(down);
        verify(recorder, never()).recordRefund(any());
    }
}
