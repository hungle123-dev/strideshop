package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.exception.OrderNotPayableException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.PaymentAttemptView;
import com.strideshop.payment.application.port.driving.StartPaymentAttemptUseCase;

/**
 * ORD-05: ordering checks access and that the order still waits for a card; payment does the rest.
 */
class StartCardPaymentServiceTest {

    private static final String NUMBER = "SS-2026-000041";
    private static final OrderViewer VIEWER = new OrderViewer(null, "the-token");
    private static final UUID ORDER = UUID.fromString("0a000000-0000-4000-8000-000000000041");

    private final OrderAccess access = mock(OrderAccess.class);
    private final StartPaymentAttemptUseCase startPaymentAttempt =
            mock(StartPaymentAttemptUseCase.class);
    private final StartCardPaymentService service =
            new StartCardPaymentService(access, startPaymentAttempt);

    @Test
    void pendingCardOrder_startsAnAttempt() {
        givenOrder(PaymentMethod.CARD, OrderStatus.PENDING_PAYMENT);
        PaymentAttemptView attempt = new PaymentAttemptView("FAKE", "pi_1", "pi_1_secret");
        when(startPaymentAttempt.start(ORDER)).thenReturn(attempt);

        assertThat(service.start(NUMBER, VIEWER)).isSameAs(attempt);
    }

    @Test
    void codOrder_isNotPayable() {
        givenOrder(PaymentMethod.COD, OrderStatus.CONFIRMED_COD);

        assertThatThrownBy(() -> service.start(NUMBER, VIEWER))
                .isInstanceOf(OrderNotPayableException.class)
                .hasFieldOrPropertyWithValue("code", "ORDER_NOT_PAYABLE");
        verifyNoInteractions(startPaymentAttempt);
    }

    @ParameterizedTest
    @EnumSource(
            value = OrderStatus.class,
            names = {"PAID", "EXPIRED", "CANCELLED"})
    void cardOrderNoLongerWaiting_isNotPayable(OrderStatus status) {
        givenOrder(PaymentMethod.CARD, status);

        assertThatThrownBy(() -> service.start(NUMBER, VIEWER))
                .isInstanceOf(OrderNotPayableException.class);
        verifyNoInteractions(startPaymentAttempt);
    }

    @Test
    void noAccess_isNotFound_beforeAnythingElse() {
        when(access.open(NUMBER, VIEWER)).thenThrow(new OrderNotFoundException(NUMBER));

        assertThatThrownBy(() -> service.start(NUMBER, VIEWER))
                .isInstanceOf(OrderNotFoundException.class);
        verifyNoInteractions(startPaymentAttempt);
    }

    private void givenOrder(PaymentMethod method, OrderStatus status) {
        Order order =
                Order.builder()
                        .id(ORDER)
                        .number(OrderNumber.parse(NUMBER))
                        .paymentMethod(method)
                        .placedAt(Instant.parse("2026-12-12T10:00:00Z"))
                        .status(status)
                        .build();
        when(access.open(NUMBER, VIEWER)).thenReturn(order);
    }
}
