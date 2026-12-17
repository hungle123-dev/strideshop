package com.strideshop.ordering.infrastructure.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.strideshop.catalog.application.port.driving.RecordSalesUseCase;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

/** REV-06: a pair counts as sold once, when the order is certain, and no longer once cancelled. */
class SalesCountConsumerTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final UUID ORDER = UUID.randomUUID();
    private static final Map<UUID, Integer> BOUGHT = Map.of(UUID.randomUUID(), 2);

    private final RecordSalesUseCase sales = mock(RecordSalesUseCase.class);
    private final SalesCountConsumer consumer = new SalesCountConsumer(sales);

    @Test
    void codPlaced_isSold() {
        consumer.onPlaced(placed(PaymentMethod.COD));

        verify(sales).sold(BOUGHT);
    }

    @Test
    void cardOrder_isSoldOnlyOncePaid() {
        consumer.onPlaced(placed(PaymentMethod.CARD));
        verifyNoInteractions(sales);

        consumer.onPaid(OrderPaidEvent.of(ORDER, null, BOUGHT, "pi_1", NOW));
        verify(sales).sold(BOUGHT);
    }

    @ParameterizedTest
    @EnumSource(
            value = OrderStatus.class,
            names = {"PAID", "CONFIRMED_COD", "PROCESSING", "SHIPPED"})
    void soldOrderCancelled_isTakenBack(OrderStatus previous) {
        consumer.onCancelled(OrderCancelledEvent.of(ORDER, previous, BOUGHT, false, NOW));

        verify(sales).unsold(BOUGHT);
        verifyNoMoreInteractions(sales);
    }

    @Test
    void orderCancelledBeforeItWasPaid_wasNeverSold() {
        consumer.onCancelled(
                OrderCancelledEvent.of(ORDER, OrderStatus.PENDING_PAYMENT, BOUGHT, false, NOW));

        verifyNoInteractions(sales);
    }

    private static OrderPlacedEvent placed(PaymentMethod method) {
        return OrderPlacedEvent.of(ORDER, "SS-2026-000001", null, BOUGHT, method, NOW);
    }
}
