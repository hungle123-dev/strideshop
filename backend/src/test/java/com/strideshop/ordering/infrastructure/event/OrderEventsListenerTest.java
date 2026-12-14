package com.strideshop.ordering.infrastructure.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.cart.application.port.driving.RemovePurchasedItemsUseCase;
import com.strideshop.ordering.application.port.driving.SendOrderConfirmationUseCase;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.model.PaymentMethod;

/** TD-10, D-6, BD-13: when the bought items leave the cart and a confirmation goes out. */
class OrderEventsListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
    private static final UUID ORDER = UUID.randomUUID();
    private static final UUID CART = UUID.randomUUID();
    private static final Map<UUID, Integer> BOUGHT = Map.of(UUID.randomUUID(), 2);

    private final RemovePurchasedItemsUseCase purchasedItems =
            mock(RemovePurchasedItemsUseCase.class);
    private final SendOrderConfirmationUseCase confirmation =
            mock(SendOrderConfirmationUseCase.class);
    private final OrderEventsListener listener =
            new OrderEventsListener(purchasedItems, confirmation);

    @Test
    void codPlaced_isCertain_itemsLeaveTheCart_confirmationSent() {
        listener.onPlaced(
                OrderPlacedEvent.of(ORDER, "SS-2026-000001", CART, BOUGHT, PaymentMethod.COD, NOW));

        verify(purchasedItems).remove(CART, BOUGHT);
        verify(confirmation).send(ORDER);
    }

    @Test
    void cardPlaced_waitsForPayment_cartKept_noMail() {
        listener.onPlaced(
                OrderPlacedEvent.of(
                        ORDER, "SS-2026-000001", CART, BOUGHT, PaymentMethod.CARD, NOW));

        verifyNoInteractions(purchasedItems, confirmation);
    }

    @Test
    void cardPaid_itemsLeaveTheCart_confirmationSent() {
        listener.onPaid(OrderPaidEvent.of(ORDER, CART, BOUGHT, "pi_1", NOW));

        verify(purchasedItems).remove(CART, BOUGHT);
        verify(confirmation).send(ORDER);
    }
}
