package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driven.PaymentGatewayPort;
import com.strideshop.ordering.application.port.driven.PaymentRepositoryPort;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.exception.OrderNotPayableException;
import com.strideshop.ordering.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderCharges;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.Payment;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.PaymentProvider;
import com.strideshop.ordering.domain.model.PaymentStatus;
import com.strideshop.ordering.domain.model.ShippingAddress;

/** ORD-05 after the G4.06 fix: the gateway is called after the order is committed, once. */
class StartCardPaymentServiceTest {

    private static final Instant PLACED = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant NOW = PLACED.plusSeconds(30);
    private static final Currency VND = Currency.getInstance("VND");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 9);
    private static final String TOKEN = "the-token";
    private static final PaymentIntentView INTENT =
            new PaymentIntentView(PaymentProvider.STRIPE, "pi_123", "pi_123_secret_abc");

    private OrderRepositoryPort orders;
    private PaymentRepositoryPort payments;
    private PaymentGatewayPort gateway;
    private StartCardPaymentService service;

    @BeforeEach
    void setUp() {
        orders = mock(OrderRepositoryPort.class);
        payments = mock(PaymentRepositoryPort.class);
        gateway = mock(PaymentGatewayPort.class);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service =
                new StartCardPaymentService(
                        new GuestOrderAccess(orders, clock), payments, gateway, clock);
        when(payments.findByOrderId(any())).thenReturn(Optional.empty());
        when(gateway.createPaymentIntent(any(), any(), any())).thenReturn(INTENT);
    }

    @Test
    void firstCall_createsTheIntentForTheTotal_andRecordsAPendingPayment() {
        Order order = given(order(PaymentMethod.CARD));

        PaymentIntentView intent = service.start(NUMBER.value(), TOKEN);

        assertThat(intent).isEqualTo(INTENT);
        verify(gateway).createPaymentIntent(order.getId(), NUMBER, vnd(1_830_000));
        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(payments).save(saved.capture());
        assertThat(saved.getValue().getOrderId()).isEqualTo(order.getId());
        assertThat(saved.getValue().getProvider()).isEqualTo(PaymentProvider.STRIPE);
        assertThat(saved.getValue().getProviderRef()).isEqualTo("pi_123");
        assertThat(saved.getValue().getAmount()).isEqualTo(vnd(1_830_000));
        assertThat(saved.getValue().getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void laterCall_readsTheSameIntentBack_withoutCreatingAnother() {
        Order order = given(order(PaymentMethod.CARD));
        Payment existing =
                Payment.start(
                        order.getId(), PaymentProvider.STRIPE, "pi_123", vnd(1_830_000), PLACED);
        when(payments.findByOrderId(order.getId())).thenReturn(Optional.of(existing));
        when(gateway.retrievePaymentIntent(NUMBER, "pi_123")).thenReturn(INTENT);

        assertThat(service.start(NUMBER.value(), TOKEN)).isEqualTo(INTENT);
        verify(gateway, never()).createPaymentIntent(any(), any(), any());
        verify(payments, never()).save(any());
    }

    @Test
    void concurrentCallSavedFirst_isTheSameIntent_soTheDuplicateIsIgnored() {
        given(order(PaymentMethod.CARD));
        when(payments.save(any())).thenThrow(new DataIntegrityViolationException("uk_payment"));

        assertThat(service.start(NUMBER.value(), TOKEN)).isEqualTo(INTENT);
    }

    @Test
    void gatewayDown_propagates_andNothingIsRecorded() {
        given(order(PaymentMethod.CARD));
        when(gateway.createPaymentIntent(any(), any(), any()))
                .thenThrow(new PaymentProviderUnavailableException(NUMBER.value(), null));

        assertThatThrownBy(() -> service.start(NUMBER.value(), TOKEN))
                .isInstanceOf(PaymentProviderUnavailableException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_PROVIDER_UNAVAILABLE");
        verify(payments, never()).save(any());
    }

    @Test
    void codOrder_isNotPayable() {
        given(order(PaymentMethod.COD));

        assertThatThrownBy(() -> service.start(NUMBER.value(), TOKEN))
                .isInstanceOf(OrderNotPayableException.class)
                .hasFieldOrPropertyWithValue("code", "ORDER_NOT_PAYABLE");
        verifyNoInteractions(gateway, payments);
    }

    @Test
    void expiredCardOrder_isNotPayable() {
        Order order = order(PaymentMethod.CARD);
        order.expire(PLACED.plusSeconds(10));
        given(order);

        assertThatThrownBy(() -> service.start(NUMBER.value(), TOKEN))
                .isInstanceOf(OrderNotPayableException.class);
        verifyNoInteractions(gateway, payments);
    }

    @Test
    void wrongToken_isNotFound_beforeTheGatewayIsAsked() {
        given(order(PaymentMethod.CARD));

        assertThatThrownBy(() -> service.start(NUMBER.value(), "someone-else"))
                .isInstanceOf(OrderNotFoundException.class);
        verifyNoInteractions(gateway, payments);
    }

    private Order given(Order order) {
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order));
        return order;
    }

    private static Order order(PaymentMethod method) {
        Order order =
                Order.place(
                        NUMBER,
                        null,
                        null,
                        new Email("guest@example.com"),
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
                                        vnd(900_000),
                                        2)),
                        new OrderCharges(vnd(1_800_000), vnd(0), vnd(30_000), vnd(1_830_000)),
                        method,
                        PLACED);
        order.grantGuestAccess(OrderAccessTokens.hash(TOKEN));
        return order;
    }

    private static Money vnd(long amount) {
        return Money.ofMinor(amount, VND);
    }
}
