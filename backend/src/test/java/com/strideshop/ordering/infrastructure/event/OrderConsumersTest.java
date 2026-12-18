package com.strideshop.ordering.infrastructure.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.ordering.application.port.driving.SendOrderConfirmationUseCase;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.model.PaymentMethod;

/**
 * BD-13: when a confirmation goes out. The bought items leave the cart inside the placing
 * transaction since REV-07 (PlaceOrderServiceTest), not here.
 */
class OrderConsumersTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
    private static final UUID ORDER = UUID.randomUUID();
    private static final UUID CART = UUID.randomUUID();
    private static final Map<UUID, Integer> BOUGHT = Map.of(UUID.randomUUID(), 2);

    private final SendOrderConfirmationUseCase confirmation =
            mock(SendOrderConfirmationUseCase.class);
    private final OrderConfirmationConsumer mail = new OrderConfirmationConsumer(confirmation);

    @Test
    void codPlaced_isCertain_confirmationSent() {
        OrderPlacedEvent event =
                OrderPlacedEvent.of(ORDER, "SS-2026-000001", CART, BOUGHT, PaymentMethod.COD, NOW);

        mail.onPlaced(event);

        verify(confirmation).send(ORDER);
    }

    @Test
    void cardPlaced_waitsForPayment_noMail() {
        OrderPlacedEvent event =
                OrderPlacedEvent.of(ORDER, "SS-2026-000001", CART, BOUGHT, PaymentMethod.CARD, NOW);

        mail.onPlaced(event);

        verifyNoInteractions(confirmation);
    }

    @Test
    void cardPaid_confirmationSent() {
        OrderPaidEvent event = OrderPaidEvent.of(ORDER, CART, BOUGHT, "pi_1", NOW);

        mail.onPaid(event);

        verify(confirmation).send(ORDER);
    }
}
