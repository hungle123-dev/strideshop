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

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;

import com.strideshop.cart.application.port.driving.RestoreCartItemsUseCase;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.application.port.driving.LockStockUseCase;
import com.strideshop.inventory.application.port.driving.ReleaseReservationUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.PaymentClosing;
import com.strideshop.payment.application.port.driving.ClosePaymentUseCase;

/**
 * ORD-07, REV-07: release the hold, close the order and put its items back in the cart, only once
 * its payment could be closed.
 */
class PendingOrderCloserTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:20:00Z");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 11);
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000011");
    private static final UUID CART = UUID.randomUUID();
    private static final UUID SKU = UUID.randomUUID();
    private static final Map<UUID, Integer> ITEMS = Map.of(SKU, 2);

    private OrderRepositoryPort orders;
    private LockStockUseCase lockStock;
    private ClosePaymentUseCase closePayment;
    private ReleaseReservationUseCase releaseReservation;
    private DomainEventPublisher events;
    private RestoreCartItemsUseCase cartItems;
    private PendingOrderCloser closer;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepositoryPort.class);
        lockStock = mock(LockStockUseCase.class);
        closePayment = mock(ClosePaymentUseCase.class);
        releaseReservation = mock(ReleaseReservationUseCase.class);
        events = mock(DomainEventPublisher.class);
        cartItems = mock(RestoreCartItemsUseCase.class);
        closer =
                new PendingOrderCloser(
                        orders, lockStock, closePayment, releaseReservation, cartItems, events);
        when(closePayment.close(ORDER)).thenReturn(PaymentClosing.CLOSED);
    }

    @Nested
    class Expire {

        @Test
        void closesThePayment_releasesTheHold_andExpires() {
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);

            assertThat(closer.expire(ORDER, NOW)).isTrue();

            assertThat(order.getStatus()).isEqualTo(OrderStatus.EXPIRED);
            assertThat(order.getHistory().getLast().at()).isEqualTo(NOW);
            verify(closePayment).close(ORDER);
            verify(releaseReservation).release(ORDER);
            verify(orders).save(order);
            verify(events).publishAll(List.of());
            // B-7: the shopper did not buy, the shopping did not end: the items go back
            verify(cartItems).restore(NUMBER.value(), null, CART, ITEMS);
        }

        @ParameterizedTest
        @EnumSource(
                value = OrderStatus.class,
                names = {"PAID", "EXPIRED", "CANCELLED"})
        void orderNoLongerPending_isLeftAlone(OrderStatus status) {
            givenOrder(status);

            assertThat(closer.expire(ORDER, NOW)).isFalse();
            verifyNoInteractions(closePayment, releaseReservation, events, cartItems);
            verify(orders, never()).save(any());
        }

        @Test
        void paymentStartedAfterItWasSettled_isLeftForTheNextRun() {
            // an attempt opened after the job asked the provider: it may still pay
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);
            when(closePayment.close(ORDER)).thenReturn(PaymentClosing.ATTEMPT_OPEN);

            assertThat(closer.expire(ORDER, NOW)).isFalse();
            assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
            verifyNoInteractions(releaseReservation, events);
        }

        @Test
        void paidJustAfterTheOrderWasRead_isLeftAlone() {
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);
            when(closePayment.close(ORDER)).thenReturn(PaymentClosing.PAID);

            assertThat(closer.expire(ORDER, NOW)).isFalse();
            assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
            verifyNoInteractions(releaseReservation, events, cartItems);
            verify(orders, never()).save(any());
        }

        /** The cart was changed in another tab at that moment: the whole close rolls back. */
        @Test
        void cartThatCannotTakeTheItemsBack_propagates() {
            givenOrder(OrderStatus.PENDING_PAYMENT);
            doThrow(new IllegalStateException("cart changed"))
                    .when(cartItems)
                    .restore(NUMBER.value(), null, CART, ITEMS);

            assertThatThrownBy(() -> closer.expire(ORDER, NOW))
                    .isInstanceOf(IllegalStateException.class);
            verifyNoInteractions(events);
        }

        @Test
        void releaseFails_propagates_andTheOrderIsNotSaved() {
            givenOrder(OrderStatus.PENDING_PAYMENT);
            doThrow(new IllegalStateException("No reservation"))
                    .when(releaseReservation)
                    .release(ORDER);

            assertThatThrownBy(() -> closer.expire(ORDER, NOW))
                    .isInstanceOf(IllegalStateException.class);
            verify(orders, never()).save(any());
            verifyNoInteractions(events);
        }

        @Test
        void unknownOrder_fails() {
            when(orders.findById(ORDER)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> closer.expire(ORDER, NOW))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(ORDER.toString());
        }
    }

    /** ORD-09: a member cancels an order still waiting for money that can no longer come. */
    @Nested
    class Cancel {

        @Test
        void closesThePayment_releasesTheHold_andCancels() {
            Order order = givenOrder(OrderStatus.PENDING_PAYMENT);

            assertThat(closer.cancel(ORDER, NOW)).isEqualTo(PendingOrderCloser.Closing.CLOSED);

            assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(order.getHistory().getLast().note()).isEqualTo("cancelled by customer");
            assertThat(order.getHistory().getLast().by()).isEqualTo(order.getCustomerId());
            assertThat(order.isRefundRequired()).isFalse();
            verify(closePayment).close(ORDER);
            verify(releaseReservation).release(ORDER);
            verify(orders).save(order);
            // "Đổi cách thanh toán": the checkout opened next must already see the items
            verify(cartItems).restore(NUMBER.value(), order.getCustomerId(), CART, ITEMS);
        }

        /**
         * The lock order of placing an order: stock, then payment, then order, then the cart row.
         * Payment first, or the cart before the stock, would deadlock with a checkout.
         */
        @Test
        void locksStockFirst_andTheCartLast() {
            givenOrder(OrderStatus.PENDING_PAYMENT);

            closer.cancel(ORDER, NOW);

            InOrder locks = inOrder(lockStock, closePayment, releaseReservation, orders, cartItems);
            locks.verify(lockStock).lock(List.of(SKU));
            locks.verify(closePayment).close(ORDER);
            locks.verify(releaseReservation).release(ORDER);
            locks.verify(orders).save(any());
            locks.verify(cartItems).restore(any(), any(), any(), any());
        }

        @Test
        void paidMeanwhile_isLeftForTheCaller() {
            givenOrder(OrderStatus.PAID);

            assertThat(closer.cancel(ORDER, NOW)).isEqualTo(PendingOrderCloser.Closing.PAID);
            verifyNoInteractions(closePayment, releaseReservation, cartItems);
        }
    }

    private Order givenOrder(OrderStatus status) {
        Order order =
                Order.builder()
                        .id(ORDER)
                        .number(NUMBER)
                        .cartId(CART)
                        .lines(
                                List.of(
                                        new OrderLine(
                                                SKU,
                                                "Aero Runner",
                                                "Midnight Black",
                                                "42",
                                                "https://cdn.example/AERO1/1.webp",
                                                Money.ofMinor(900_000, Currency.getInstance("VND")),
                                                2)))
                        .paymentMethod(PaymentMethod.CARD)
                        .placedAt(NOW.minusSeconds(20 * 60))
                        .status(status)
                        .build();
        when(orders.findById(ORDER)).thenReturn(Optional.of(order));
        return order;
    }
}
