package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.strideshop.common.domain.event.DomainEvent;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.inventory.domain.exception.ReservationNotActiveException;
import com.strideshop.inventory.domain.model.ReservationStatus;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driven.PaymentRepositoryPort;
import com.strideshop.ordering.application.port.driven.ProcessedWebhookEventPort;
import com.strideshop.ordering.application.service.CardPaymentRecorder.Outcome;
import com.strideshop.ordering.application.service.CardPaymentRecorder.PaymentConfirmation;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.Payment;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.PaymentProvider;
import com.strideshop.ordering.domain.model.PaymentStatus;

/** ORD-06: what the webhook writes, and in which case it writes nothing (FR-CHK-07/08, BD-11). */
class CardPaymentRecorderTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:05:00Z");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 7);
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000007");
    private static final UUID CART = UUID.fromString("c0000000-0000-4000-8000-000000000007");
    private static final String REF = "pi_3Paid";
    private static final String EVENT = "evt_1";
    private static final String TYPE = "payment_intent.succeeded";

    private PaymentRepositoryPort payments;
    private OrderRepositoryPort orders;
    private ProcessedWebhookEventPort processedEvents;
    private CommitReservationUseCase commitReservation;
    private DomainEventPublisher events;
    private CardPaymentRecorder recorder;

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepositoryPort.class);
        orders = mock(OrderRepositoryPort.class);
        processedEvents = mock(ProcessedWebhookEventPort.class);
        commitReservation = mock(CommitReservationUseCase.class);
        events = mock(DomainEventPublisher.class);
        recorder =
                new CardPaymentRecorder(
                        payments,
                        orders,
                        processedEvents,
                        commitReservation,
                        events,
                        Clock.fixed(NOW, ZoneOffset.UTC));
        when(processedEvents.markProcessed(anyString(), anyString(), any())).thenReturn(true);
    }

    @Nested
    class Confirm {

        @Test
        void pendingOrder_isPaid_stockIsCommitted_andOrderPaidIsAnnounced() {
            Payment payment = givenPayment(PaymentStatus.PENDING);
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);

            PaymentConfirmation result = recorder.confirm(EVENT, TYPE, REF);

            assertThat(result).isEqualTo(new PaymentConfirmation(Outcome.PAID, NUMBER));
            verify(processedEvents).markProcessed(EVENT, TYPE, NOW);
            assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
            assertThat(order.getPaymentRef()).isEqualTo(REF);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
            verify(commitReservation).commit(ORDER);
            verify(payments).save(payment);
            verify(orders).save(order);
            assertThat(published())
                    .singleElement()
                    .isInstanceOfSatisfying(
                            OrderPaidEvent.class,
                            event -> {
                                assertThat(event.orderId()).isEqualTo(ORDER);
                                assertThat(event.cartId()).isEqualTo(CART);
                                assertThat(event.paymentRef()).isEqualTo(REF);
                            });
        }

        @Test
        void sameEventAgain_changesNothing() {
            givenPayment(PaymentStatus.SUCCEEDED);
            givenOrder(OrderStatus.PENDING_PAYMENT);
            when(processedEvents.markProcessed(EVENT, TYPE, NOW)).thenReturn(false);

            PaymentConfirmation result = recorder.confirm(EVENT, TYPE, REF);

            assertThat(result.outcome()).isEqualTo(Outcome.ALREADY_PROCESSED);
            verifyNoInteractions(commitReservation, events);
            verify(payments, never()).save(any());
            verify(orders, never()).save(any());
        }

        @Test
        void orderAlreadyPaid_byAnotherPath_isRecordedButNotPaidTwice() {
            // ADR-0010: the expiry job (ORD-07) asks the gateway and may mark it paid first
            givenPayment(PaymentStatus.SUCCEEDED);
            givenOrder(OrderStatus.PAID);

            PaymentConfirmation result = recorder.confirm(EVENT, TYPE, REF);

            assertThat(result.outcome()).isEqualTo(Outcome.ALREADY_PROCESSED);
            verify(processedEvents).markProcessed(EVENT, TYPE, NOW);
            verifyNoInteractions(commitReservation, events);
            verify(orders, never()).save(any());
        }

        @Test
        void expiredOrder_needsARefund_andNothingIsWrittenYet() {
            Payment payment = givenPayment(PaymentStatus.PENDING);
            Order order = givenOrder(OrderStatus.EXPIRED);

            PaymentConfirmation result = recorder.confirm(EVENT, TYPE, REF);

            assertThat(result).isEqualTo(new PaymentConfirmation(Outcome.REFUND_REQUIRED, NUMBER));
            // no dedupe row: if the refund fails, Stripe's retry must reach the refund again
            verifyNoInteractions(processedEvents, commitReservation, events);
            verify(payments, never()).save(any());
            assertThat(order.getStatus()).isEqualTo(OrderStatus.EXPIRED);
            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
        }

        @Test
        void cancelledOrder_needsARefund_too() {
            givenPayment(PaymentStatus.PENDING);
            givenOrder(OrderStatus.CANCELLED);

            assertThat(recorder.confirm(EVENT, TYPE, REF).outcome())
                    .isEqualTo(Outcome.REFUND_REQUIRED);
        }

        @Test
        void endedOrder_alreadyRefunded_isDone() {
            givenPayment(PaymentStatus.REFUNDED);
            givenOrder(OrderStatus.EXPIRED);

            assertThat(recorder.confirm(EVENT, TYPE, REF).outcome())
                    .isEqualTo(Outcome.ALREADY_PROCESSED);
            verifyNoInteractions(processedEvents);
        }

        @Test
        void unknownPayment_fails_soTheGatewaySendsItAgain() {
            when(payments.findByProviderRef(REF)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recorder.confirm(EVENT, TYPE, REF))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(REF);
            verifyNoInteractions(processedEvents, commitReservation, events);
        }

        @Test
        void paymentWithoutOrder_fails() {
            givenPayment(PaymentStatus.PENDING);
            when(orders.findById(ORDER)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recorder.confirm(EVENT, TYPE, REF))
                    .isInstanceOf(IllegalStateException.class);
            verifyNoInteractions(processedEvents);
        }

        @Test
        void stockCommitFails_propagates_andNothingIsAnnounced() {
            givenPayment(PaymentStatus.PENDING);
            givenOrder(OrderStatus.PENDING_PAYMENT);
            doThrow(
                            new ReservationNotActiveException(
                                    UUID.randomUUID(), ReservationStatus.RELEASED))
                    .when(commitReservation)
                    .commit(ORDER);

            assertThatThrownBy(() -> recorder.confirm(EVENT, TYPE, REF))
                    .isInstanceOf(ReservationNotActiveException.class);
            // the transaction rolls back, dedupe row included; nothing goes out
            verifyNoInteractions(events);
        }
    }

    @Nested
    class RecordRefund {

        @Test
        void pendingPayment_goesThroughSucceeded_toRefunded() {
            Payment payment = givenPayment(PaymentStatus.PENDING);

            recorder.recordRefund(REF);

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
            assertThat(payment.getUpdatedAt()).isEqualTo(NOW);
            verify(payments).save(payment);
        }

        @Test
        void succeededPayment_isRefunded() {
            Payment payment = givenPayment(PaymentStatus.SUCCEEDED);

            recorder.recordRefund(REF);

            assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        }

        @Test
        void alreadyRefunded_isLeftAlone() {
            givenPayment(PaymentStatus.REFUNDED);

            recorder.recordRefund(REF);

            verify(payments, never()).save(any());
        }

        @Test
        void unknownPayment_fails() {
            when(payments.findByProviderRef(REF)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> recorder.recordRefund(REF))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    private Payment givenPayment(PaymentStatus status) {
        Payment payment =
                Payment.builder()
                        .id(UUID.randomUUID())
                        .orderId(ORDER)
                        .provider(PaymentProvider.STRIPE)
                        .providerRef(REF)
                        .amount(Money.ofMinor(930_000, Currency.getInstance("VND")))
                        .status(status)
                        .createdAt(NOW.minusSeconds(300))
                        .updatedAt(NOW.minusSeconds(300))
                        .build();
        when(payments.findByProviderRef(REF)).thenReturn(Optional.of(payment));
        return payment;
    }

    private Order givenOrder(OrderStatus status) {
        Order order =
                Order.builder()
                        .id(ORDER)
                        .number(NUMBER)
                        .cartId(CART)
                        .paymentMethod(PaymentMethod.CARD)
                        .placedAt(NOW.minusSeconds(300))
                        .status(status)
                        .build();
        when(orders.findById(ORDER)).thenReturn(Optional.of(order));
        return order;
    }

    @SuppressWarnings("unchecked")
    private List<DomainEvent> published() {
        ArgumentCaptor<List<DomainEvent>> captor = ArgumentCaptor.forClass(List.class);
        verify(events).publishAll(captor.capture());
        return captor.getValue();
    }
}
