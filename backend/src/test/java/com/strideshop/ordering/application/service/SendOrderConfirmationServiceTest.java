package com.strideshop.ordering.application.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.ordering.application.port.driven.OrderNotificationPort;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.model.Order;

class SendOrderConfirmationServiceTest {

    private final OrderRepositoryPort orders = mock(OrderRepositoryPort.class);
    private final OrderNotificationPort notifications = mock(OrderNotificationPort.class);
    private final SendOrderConfirmationService service =
            new SendOrderConfirmationService(orders, notifications);

    @Test
    void sendsTheStoredOrder() {
        UUID id = UUID.randomUUID();
        Order order = Order.builder().id(id).build();
        when(orders.findById(id)).thenReturn(Optional.of(order));

        service.send(id);

        verify(notifications).sendOrderConfirmation(order);
    }

    @Test
    void missingOrder_sendsNothing() {
        UUID id = UUID.randomUUID();
        when(orders.findById(id)).thenReturn(Optional.empty());

        service.send(id);

        verifyNoInteractions(notifications);
    }
}
