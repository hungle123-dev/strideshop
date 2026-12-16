package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.StaffTransition;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderCharges;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.application.port.driving.GetRefundStatusUseCase;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;

/** ORD-10: which way a staff transition goes, and the refund only after the cancel committed. */
class TransitionOrderServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T09:00:00Z");
    private static final Currency VND = Currency.getInstance("VND");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 31);
    private static final UUID STAFF = UUID.fromString("5a000000-0000-4000-8000-000000000031");

    private OrderRepositoryPort orders;
    private OrderAdvancer advancer;
    private OrderCanceller canceller;
    private RefundPaymentUseCase refundPayment;
    private GetRefundStatusUseCase refunds;
    private TransitionOrderService service;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepositoryPort.class);
        advancer = mock(OrderAdvancer.class);
        canceller = mock(OrderCanceller.class);
        refundPayment = mock(RefundPaymentUseCase.class);
        refunds = mock(GetRefundStatusUseCase.class);
        service =
                new TransitionOrderService(
                        orders,
                        advancer,
                        canceller,
                        refundPayment,
                        refunds,
                        Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @ParameterizedTest
    @EnumSource(
            value = StaffTransition.class,
            names = {"PROCESSING", "SHIPPED", "DELIVERED"})
    void shippingSteps_goThroughTheAdvancer_andNeverTouchStockOrMoney(StaffTransition to) {
        Order order = givenOrder(PaymentMethod.CARD, true);
        TransitionOrderCommand command = command(to);

        OrderDetailView view = service.transition(command);

        verify(advancer).advance(order.getId(), command, NOW);
        verifyNoInteractions(canceller, refundPayment, refunds);
        assertThat(view.orderNumber()).isEqualTo(NUMBER.value());
        assertThat(view.refundStatus()).isEqualTo(RefundStatus.NONE);
    }

    @Test
    void cancellingAPaidOrder_cancelsFirst_thenRefunds_outsideTheTransaction() {
        Order order = givenOrder(PaymentMethod.CARD, true);
        whenCancelled(order, true);
        when(refunds.refundStatus(order.getId())).thenReturn(RefundStatus.REFUNDED);

        OrderDetailView view = service.transition(command(StaffTransition.CANCELLED));

        InOrder steps = inOrder(canceller, refundPayment);
        steps.verify(canceller)
                .cancelForStaff(order.getId(), command(StaffTransition.CANCELLED), NOW);
        steps.verify(refundPayment).refund(order.getId());
        verifyNoInteractions(advancer);
        assertThat(view.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(view.refundStatus()).isEqualTo(RefundStatus.REFUNDED);
    }

    @Test
    void cancellingACodOrder_refundsNothing() {
        Order order = givenOrder(PaymentMethod.COD, false);
        whenCancelled(order, false);

        OrderDetailView view = service.transition(command(StaffTransition.CANCELLED));

        verifyNoInteractions(refundPayment, refunds);
        assertThat(view.refundStatus()).isEqualTo(RefundStatus.NONE);
    }

    @Test
    void providerDownAfterTheCancel_leavesTheRefundToTheJob() {
        Order order = givenOrder(PaymentMethod.CARD, true);
        whenCancelled(order, true);
        doThrow(new PaymentProviderUnavailableException("down", null))
                .when(refundPayment)
                .refund(order.getId());
        when(refunds.refundStatus(order.getId())).thenReturn(RefundStatus.PENDING);

        OrderDetailView view = service.transition(command(StaffTransition.CANCELLED));

        assertThat(view.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(view.refundStatus()).isEqualTo(RefundStatus.PENDING);
    }

    /** The money may still be on its way: only the customer or the expiry job, after asking. */
    @Test
    void orderStillWaitingForMoney_isNotCancelledByStaff() {
        givenOrder(PaymentMethod.CARD, false);

        assertThatThrownBy(() -> service.transition(command(StaffTransition.CANCELLED)))
                .isInstanceOfSatisfying(
                        InvalidOrderTransitionException.class,
                        e -> {
                            assertThat(e.getFrom()).isEqualTo(OrderStatus.PENDING_PAYMENT);
                            assertThat(e.getTo()).isEqualTo(OrderStatus.CANCELLED);
                        });
        verifyNoInteractions(canceller, advancer, refundPayment);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SS-2026-999999", "not-a-number"})
    void unknownOrMalformedNumber_isNotFound(String number) {
        when(orders.findByNumber(any())).thenReturn(Optional.empty());

        assertThatThrownBy(
                        () ->
                                service.transition(
                                        new TransitionOrderCommand(
                                                number,
                                                null,
                                                StaffTransition.PROCESSING,
                                                null,
                                                null,
                                                STAFF)))
                .isInstanceOf(OrderNotFoundException.class);
        verifyNoInteractions(advancer, canceller);
    }

    /** G4.06, REV-03: the provider is called here, so no connection may be held around it. */
    @Test
    void opensNoTransactionOfItsOwn() {
        assertThat(TransitionOrderService.class.getAnnotation(Transactional.class)).isNull();
        assertThat(Arrays.stream(TransitionOrderService.class.getDeclaredMethods()))
                .noneMatch(m -> m.isAnnotationPresent(Transactional.class));
    }

    private static TransitionOrderCommand command(StaffTransition to) {
        return new TransitionOrderCommand(NUMBER.value(), null, to, "VN123", "damaged", STAFF);
    }

    /** The mocked canceller does what the real one does to the order: cancel it. */
    private void whenCancelled(Order order, boolean paid) {
        when(canceller.cancelForStaff(order.getId(), command(StaffTransition.CANCELLED), NOW))
                .thenAnswer(
                        invocation -> {
                            order.cancel("damaged", STAFF, NOW);
                            return paid;
                        });
    }

    /**
     * @param settled the order is past waiting for money: paid by card, or confirmed COD
     */
    private Order givenOrder(PaymentMethod method, boolean settled) {
        Order order =
                Order.place(
                        NUMBER,
                        UUID.randomUUID(),
                        null,
                        null,
                        new Email("buyer@example.com"),
                        new ShippingAddress(
                                "Nguyen Van A",
                                "0900000000",
                                "1 Duong ABC",
                                null,
                                null,
                                null,
                                "Ha Noi"),
                        List.of(
                                new OrderLine(
                                        UUID.randomUUID(),
                                        "Evo Runner",
                                        "Midnight Black",
                                        "42",
                                        "https://cdn.example/1.webp",
                                        Money.ofMinor(900_000, VND),
                                        1)),
                        new OrderCharges(
                                Money.ofMinor(900_000, VND),
                                Money.ofMinor(0, VND),
                                Money.ofMinor(30_000, VND),
                                Money.ofMinor(930_000, VND)),
                        method,
                        NOW.minusSeconds(3600));
        if (settled && method == PaymentMethod.CARD) {
            order.markPaid("pi_31", NOW.minusSeconds(3000));
        }
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order));
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));
        return order;
    }
}
