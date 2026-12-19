package com.strideshop.notification.application.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.notification.application.dto.OrderEmail;
import com.strideshop.notification.application.dto.OrderUpdate;
import com.strideshop.notification.application.port.driven.OrderMailPort;
import com.strideshop.ordering.application.dto.OrderEmailView;
import com.strideshop.ordering.application.port.driving.GetOrderForEmailUseCase;

class SendOrderEmailServiceTest {

    private static final UUID ORDER = UUID.randomUUID();
    private static final MoneyView PRICE = new MoneyView(900_000, "VND");
    static final OrderEmailView VIEW =
            new OrderEmailView(
                    "SS-2026-000123",
                    "lan@example.com",
                    "Tran Thi Lan",
                    true,
                    "COD",
                    List.of(
                            new OrderEmailView.Line(
                                    "Evo Runner", "Midnight Black", "42", 1, PRICE)),
                    PRICE,
                    new MoneyView(0, "VND"),
                    new MoneyView(0, "VND"),
                    PRICE);

    private final GetOrderForEmailUseCase orders = mock(GetOrderForEmailUseCase.class);
    private final OrderMailPort mail = mock(OrderMailPort.class);
    private final SendOrderEmailService service = new SendOrderEmailService(orders, mail);

    @Test
    void eachUpdate_sendsWhatTheEventSaid() {
        when(orders.get(ORDER)).thenReturn(Optional.of(VIEW));

        service.confirmed(ORDER);
        service.shipped(ORDER, "VN42");
        service.delivered(ORDER);
        service.cancelled(ORDER, true);

        verify(mail).send(new OrderEmail(OrderUpdate.CONFIRMED, VIEW, null, false));
        verify(mail).send(new OrderEmail(OrderUpdate.SHIPPED, VIEW, "VN42", false));
        verify(mail).send(new OrderEmail(OrderUpdate.DELIVERED, VIEW, null, false));
        verify(mail).send(new OrderEmail(OrderUpdate.CANCELLED, VIEW, null, true));
    }

    @Test
    void orderGone_nothingSent() {
        when(orders.get(ORDER)).thenReturn(Optional.empty());

        service.confirmed(ORDER);

        verify(mail, never()).send(any());
    }
}
