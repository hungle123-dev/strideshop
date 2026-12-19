package com.strideshop.notification.infrastructure.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.notification.application.port.driving.SendOrderEmailUseCase;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.event.OrderDeliveredEvent;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.event.OrderShippedEvent;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

/** NOTI-01: which event sends which email; what happened is read from the event (M6 plan D-5). */
class OrderEmailConsumerTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    private static final UUID ORDER = UUID.randomUUID();
    private static final UUID CART = UUID.randomUUID();
    private static final Map<UUID, Integer> BOUGHT = Map.of(UUID.randomUUID(), 2);

    private final SendOrderEmailUseCase email = mock(SendOrderEmailUseCase.class);
    private final OrderEmailConsumer consumer = new OrderEmailConsumer(email);

    @Test
    void sendsMail_outsideTheDatabaseTransaction() {
        assertThat(consumer.worksOutsideDatabase()).isTrue();
        assertThat(consumer.name()).isEqualTo("order-email");
    }

    @Test
    void codPlaced_isCertain_confirmed() {
        consumer.onPlaced(
                OrderPlacedEvent.of(ORDER, "SS-2026-000001", CART, BOUGHT, PaymentMethod.COD, NOW));

        verify(email).confirmed(ORDER);
    }

    @Test
    void cardPlaced_waitsForThePayment() {
        consumer.onPlaced(
                OrderPlacedEvent.of(
                        ORDER, "SS-2026-000001", CART, BOUGHT, PaymentMethod.CARD, NOW));

        verifyNoInteractions(email);
    }

    @Test
    void cardPaid_confirmed() {
        consumer.onPaid(OrderPaidEvent.of(ORDER, CART, BOUGHT, "pi_1", NOW));

        verify(email).confirmed(ORDER);
    }

    @Test
    void shipped_carriesTheTrackingNumberOfThatMoment() {
        consumer.onShipped(OrderShippedEvent.of(ORDER, "VN42", NOW));

        verify(email).shipped(ORDER, "VN42");
    }

    @Test
    void delivered() {
        consumer.onDelivered(OrderDeliveredEvent.of(ORDER, NOW));

        verify(email).delivered(ORDER);
    }

    @Test
    void paidOrderCancelled_saysTheMoneyComesBack() {
        consumer.onCancelled(OrderCancelledEvent.of(ORDER, OrderStatus.PAID, BOUGHT, true, NOW));

        verify(email).cancelled(ORDER, true);
    }

    @Test
    void codOrderCancelled_nothingToRefund() {
        consumer.onCancelled(
                OrderCancelledEvent.of(ORDER, OrderStatus.CONFIRMED_COD, BOUGHT, false, NOW));

        verify(email).cancelled(ORDER, false);
    }

    /** Never confirmed, and the customer just left it themselves: nothing to tell. */
    @Test
    void unpaidCardOrderCancelled_noMail() {
        consumer.onCancelled(
                OrderCancelledEvent.of(ORDER, OrderStatus.PENDING_PAYMENT, BOUGHT, false, NOW));

        verifyNoInteractions(email);
    }
}
