package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.GetOrderUseCase;
import com.strideshop.ordering.application.service.PendingOrderCloser.Closing;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.exception.PaymentNotSettledException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.PaymentSettlement;
import com.strideshop.payment.application.port.driving.GetRefundStatusUseCase;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.application.port.driving.SettlePaymentUseCase;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;

/** ORD-09: which way a cancellation goes, and the provider called only outside a transaction. */
class CancelOrderServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T09:00:00Z");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 22);
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000022");
    private static final UUID LAN = UUID.randomUUID();

    private OrderRepositoryPort orders;
    private SettlePaymentUseCase settlePayment;
    private PendingOrderCloser closer;
    private OrderCanceller canceller;
    private RefundPaymentUseCase refundPayment;
    private GetOrderUseCase getOrder;
    private CancelOrderService service;
    private OrderDetailView after;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepositoryPort.class);
        settlePayment = mock(SettlePaymentUseCase.class);
        closer = mock(PendingOrderCloser.class);
        canceller = mock(OrderCanceller.class);
        refundPayment = mock(RefundPaymentUseCase.class);
        getOrder = mock(GetOrderUseCase.class);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service =
                new CancelOrderService(
                        new OrderAccess(orders, clock),
                        settlePayment,
                        closer,
                        canceller,
                        new OrderRefunds(refundPayment, mock(GetRefundStatusUseCase.class)),
                        getOrder,
                        clock);
        after = mock(OrderDetailView.class);
        when(getOrder.get(NUMBER.value(), OrderViewer.customer(LAN))).thenReturn(after);
    }

    @Test
    void paidOrder_isCancelled_thenRefunded_afterTheTransaction() {
        givenOrder(OrderStatus.PAID);
        when(canceller.cancelForCustomer(ORDER, NOW)).thenReturn(true);

        assertThat(service.cancel(NUMBER.value(), LAN)).isSameAs(after);

        InOrder steps = inOrder(canceller, refundPayment, getOrder);
        steps.verify(canceller).cancelForCustomer(ORDER, NOW);
        steps.verify(refundPayment).refund(ORDER);
        steps.verify(getOrder).get(NUMBER.value(), OrderViewer.customer(LAN));
        verifyNoInteractions(settlePayment, closer);
    }

    @Test
    void providerDownWhenRefunding_stillAnswersWithTheCancelledOrder() {
        // the refund stays owed; the job pays it back
        givenOrder(OrderStatus.PAID);
        when(canceller.cancelForCustomer(ORDER, NOW)).thenReturn(true);
        doThrow(new PaymentProviderUnavailableException(NUMBER.value(), null))
                .when(refundPayment)
                .refund(ORDER);

        assertThat(service.cancel(NUMBER.value(), LAN)).isSameAs(after);
    }

    @Test
    void codOrder_isCancelled_withNoRefund() {
        givenOrder(OrderStatus.CONFIRMED_COD);
        when(canceller.cancelForCustomer(ORDER, NOW)).thenReturn(false);

        assertThat(service.cancel(NUMBER.value(), LAN)).isSameAs(after);

        verifyNoInteractions(refundPayment, settlePayment, closer);
    }

    @Test
    void pendingOrder_whoseMoneyCannotArrive_isClosedByTheCloser() {
        givenOrder(OrderStatus.PENDING_PAYMENT);
        when(settlePayment.settle(ORDER)).thenReturn(PaymentSettlement.CLOSABLE);
        when(closer.cancel(ORDER, NOW)).thenReturn(Closing.CLOSED);

        assertThat(service.cancel(NUMBER.value(), LAN)).isSameAs(after);

        InOrder steps = inOrder(settlePayment, closer);
        steps.verify(settlePayment).settle(ORDER);
        steps.verify(closer).cancel(ORDER, NOW);
        verifyNoInteractions(canceller, refundPayment);
    }

    @Test
    void pendingOrder_paidAtTheProvider_isCancelledAsPaid_andRefunded() {
        givenOrder(OrderStatus.PENDING_PAYMENT);
        when(settlePayment.settle(ORDER)).thenReturn(PaymentSettlement.PAID);
        when(canceller.cancelForCustomer(ORDER, NOW)).thenReturn(true);

        service.cancel(NUMBER.value(), LAN);

        verify(canceller).cancelForCustomer(ORDER, NOW);
        verify(refundPayment).refund(ORDER);
        verifyNoInteractions(closer);
    }

    @ParameterizedTest
    @EnumSource(
            value = Closing.class,
            names = {"PAID", "ENDED"})
    void pendingOrderThatChangedBeforeClosing_isDecidedAgainByTheCanceller(Closing closing) {
        // PAID: webhook came in between → cancel and refund; ENDED: expired meanwhile → its 409
        givenOrder(OrderStatus.PENDING_PAYMENT);
        when(settlePayment.settle(ORDER)).thenReturn(PaymentSettlement.CLOSABLE);
        when(closer.cancel(ORDER, NOW)).thenReturn(closing);

        service.cancel(NUMBER.value(), LAN);

        verify(canceller).cancelForCustomer(ORDER, NOW);
    }

    @Test
    void pendingOrder_withMoneyUndecided_isA503_andNothingChanges() {
        givenOrder(OrderStatus.PENDING_PAYMENT);
        when(settlePayment.settle(ORDER)).thenReturn(PaymentSettlement.UNDECIDED);

        assertThatThrownBy(() -> service.cancel(NUMBER.value(), LAN))
                .isInstanceOf(PaymentNotSettledException.class)
                .hasMessageContaining(NUMBER.value());
        verifyNoInteractions(closer, canceller, refundPayment, getOrder);
    }

    @Test
    void pendingOrder_whoseCustomerJustStartedPaying_isA503() {
        givenOrder(OrderStatus.PENDING_PAYMENT);
        when(settlePayment.settle(ORDER)).thenReturn(PaymentSettlement.CLOSABLE);
        when(closer.cancel(ORDER, NOW)).thenReturn(Closing.PAYMENT_OPEN);

        assertThatThrownBy(() -> service.cancel(NUMBER.value(), LAN))
                .isInstanceOf(PaymentNotSettledException.class);
        verifyNoInteractions(canceller, refundPayment, getOrder);
    }

    @Test
    void somebodyElsesOrder_isNotFound_andNothingIsTouched() {
        givenOrder(OrderStatus.PAID);

        assertThatThrownBy(() -> service.cancel(NUMBER.value(), UUID.randomUUID()))
                .isInstanceOf(OrderNotFoundException.class);
        verifyNoInteractions(settlePayment, closer, canceller, refundPayment);
        verify(getOrder, never()).get(any(), any());
    }

    /** G4.06, REV-03: the provider is called here, so no connection may be held around it. */
    @Test
    void opensNoTransactionOfItsOwn() {
        assertThat(CancelOrderService.class.getAnnotation(Transactional.class)).isNull();
        assertThat(Arrays.stream(CancelOrderService.class.getDeclaredMethods()))
                .noneMatch(m -> m.isAnnotationPresent(Transactional.class));
    }

    /** REV-07 "Đổi cách thanh toán": the unpaid order ends and its items go back to the cart. */
    @Test
    void cancelUnpaid_pendingOrder_isClosedByTheCloser() {
        givenOrder(OrderStatus.PENDING_PAYMENT);
        when(settlePayment.settle(ORDER)).thenReturn(PaymentSettlement.CLOSABLE);
        when(closer.cancel(ORDER, NOW)).thenReturn(Closing.CLOSED);

        assertThat(service.cancelUnpaid(NUMBER.value(), OrderViewer.customer(LAN))).isSameAs(after);

        verify(closer).cancel(ORDER, NOW);
        verifyNoInteractions(canceller, refundPayment);
    }

    /** Paid meanwhile, or COD: not something to abandon here; the page shows the new status. */
    @Test
    void cancelUnpaid_paidAtTheProvider_isRefused_andNothingIsCancelled() {
        givenOrder(OrderStatus.PENDING_PAYMENT);
        when(settlePayment.settle(ORDER)).thenReturn(PaymentSettlement.PAID);

        assertThatThrownBy(() -> service.cancelUnpaid(NUMBER.value(), OrderViewer.customer(LAN)))
                .isInstanceOf(InvalidOrderTransitionException.class);
        verifyNoInteractions(canceller, refundPayment);
    }

    @Test
    void cancelUnpaid_codOrder_isRefused() {
        givenOrder(OrderStatus.CONFIRMED_COD);

        assertThatThrownBy(() -> service.cancelUnpaid(NUMBER.value(), OrderViewer.customer(LAN)))
                .isInstanceOf(InvalidOrderTransitionException.class);
        verifyNoInteractions(settlePayment, closer, canceller, refundPayment);
    }

    private void givenOrder(OrderStatus status) {
        Order order =
                Order.builder()
                        .id(ORDER)
                        .number(NUMBER)
                        .customerId(LAN)
                        .paymentMethod(
                                status == OrderStatus.CONFIRMED_COD
                                        ? PaymentMethod.COD
                                        : PaymentMethod.CARD)
                        .placedAt(NOW.minusSeconds(600))
                        .status(status)
                        .build();
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order));
    }
}
