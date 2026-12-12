package com.strideshop.ordering.infrastructure.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.cart.application.port.driving.ClearCartUseCase;
import com.strideshop.ordering.application.port.driving.SendOrderConfirmationUseCase;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.model.PaymentMethod;

/** TD-10, D-6, BD-13: who gets the cart cleared and a confirmation, and when. */
class OrderEventsListenerTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:00:00Z");
    private static final UUID ORDER = UUID.randomUUID();
    private static final UUID CART = UUID.randomUUID();

    private final ClearCartUseCase clearCart = mock(ClearCartUseCase.class);
    private final SendOrderConfirmationUseCase confirmation =
            mock(SendOrderConfirmationUseCase.class);
    private final OrderEventsListener listener = new OrderEventsListener(clearCart, confirmation);

    @Test
    void codPlaced_isCertain_cartCleared_confirmationSent() {
        listener.onPlaced(
                OrderPlacedEvent.of(ORDER, "SS-2026-000001", CART, PaymentMethod.COD, NOW));

        verify(clearCart).clear(CART);
        verify(confirmation).send(ORDER);
    }

    @Test
    void cardPlaced_waitsForPayment_cartKept_noMail() {
        listener.onPlaced(
                OrderPlacedEvent.of(ORDER, "SS-2026-000001", CART, PaymentMethod.CARD, NOW));

        verifyNoInteractions(clearCart, confirmation);
    }

    @Test
    void cardPaid_cartCleared_confirmationSent() {
        listener.onPaid(OrderPaidEvent.of(ORDER, CART, "pi_1", NOW));

        verify(clearCart).clear(CART);
        verify(confirmation).send(ORDER);
    }
}
