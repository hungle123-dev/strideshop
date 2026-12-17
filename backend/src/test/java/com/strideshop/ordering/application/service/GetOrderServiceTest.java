package com.strideshop.ordering.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderCharges;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.application.port.driving.GetRefundStatusUseCase;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;

/** M3 plan D-10: every way of not being allowed looks the same as "no such order". */
class GetOrderServiceTest {

    private static final Instant PLACED = Instant.parse("2026-12-11T10:00:00Z");
    private static final Currency VND = Currency.getInstance("VND");
    private static final OrderNumber NUMBER = OrderNumber.of(2026, 7);
    private static final String TOKEN = "the-token";
    private static final UUID LAN = UUID.randomUUID();
    private static final UUID SKU = UUID.randomUUID();

    private final OrderRepositoryPort orders = mock(OrderRepositoryPort.class);
    private final GetRefundStatusUseCase refunds = mock(GetRefundStatusUseCase.class);

    @Test
    void rightTokenInTime_showsTheOrder() {
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order()));

        OrderDetailView view =
                service(PLACED.plusSeconds(60)).get(" ss-2026-000007 ", guest(TOKEN));

        assertThat(view.orderNumber()).isEqualTo("SS-2026-000007");
        assertThat(view.status()).isEqualTo(OrderStatus.CONFIRMED_COD);
        assertThat(view.paymentMethod()).isEqualTo(PaymentMethod.COD);
        assertThat(view.placedAt()).isEqualTo(PLACED);
        assertThat(view.email()).isEqualTo("guest@example.com");
        assertThat(view.shippingAddress().province()).isEqualTo("Ha Noi");
        assertThat(view.lines())
                .containsExactly(
                        new OrderDetailView.Line(
                                SKU,
                                "Evo Runner",
                                "Midnight Black",
                                "42",
                                "https://cdn.example/1.webp",
                                new MoneyView(900_000, "VND"),
                                2,
                                new MoneyView(1_800_000, "VND")));
        assertThat(view.subtotal()).isEqualTo(new MoneyView(1_800_000, "VND"));
        assertThat(view.discount()).isEqualTo(new MoneyView(0, "VND"));
        assertThat(view.shippingFee()).isEqualTo(new MoneyView(30_000, "VND"));
        assertThat(view.total()).isEqualTo(new MoneyView(1_830_000, "VND"));
        assertThat(view.refundStatus()).isEqualTo(RefundStatus.NONE);
        verifyNoInteractions(refunds); // nothing to refund: payment is not asked
    }

    /** ORD-09: a cancelled paid order shows whether its money is on the way back. */
    @Test
    void cancelledPaidOrder_showsTheRefundStatus_fromPayment() {
        Order order = orderOf(LAN, PaymentMethod.CARD);
        order.markPaid("pi_1", PLACED);
        order.cancel("cancelled by customer", null, PLACED);
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order));
        when(refunds.refundStatus(order.getId())).thenReturn(RefundStatus.PENDING);

        OrderDetailView view = service(PLACED).get(NUMBER.value(), OrderViewer.customer(LAN));

        assertThat(view.refundStatus()).isEqualTo(RefundStatus.PENDING);
        verify(refunds).refundStatus(order.getId());
    }

    @Test
    void wrongToken_isNotFound() {
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order()));

        assertThatThrownBy(() -> service(PLACED).get(NUMBER.value(), guest("other")))
                .isInstanceOf(OrderNotFoundException.class)
                .hasFieldOrPropertyWithValue("code", "ORDER_NOT_FOUND");
    }

    @Test
    void afterAnHour_isNotFound() {
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order()));

        assertThatThrownBy(
                        () ->
                                service(PLACED.plus(Order.GUEST_ACCESS_WINDOW))
                                        .get(NUMBER.value(), guest(TOKEN)))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void unknownOrder_isNotFound() {
        when(orders.findByNumber(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service(PLACED).get(NUMBER.value(), guest(TOKEN)))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void noToken_isNotFound(String token) {
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order()));

        assertThatThrownBy(() -> service(PLACED).get(NUMBER.value(), guest(token)))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void customersOrder_opensForThatAccount_atAnyTime() {
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(orderOf(LAN)));

        OrderDetailView view =
                service(PLACED.plus(Duration.ofDays(400)))
                        .get(NUMBER.value(), OrderViewer.customer(LAN));

        assertThat(view.orderNumber()).isEqualTo(NUMBER.value());
        assertThat(view.statusHistory())
                .containsExactly(
                        new OrderDetailView.StatusStep(OrderStatus.PENDING_PAYMENT, PLACED),
                        new OrderDetailView.StatusStep(OrderStatus.CONFIRMED_COD, PLACED));
    }

    @Test
    void customersOrder_isNotFound_forAnybodyElse() {
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(orderOf(LAN)));

        for (OrderViewer other :
                List.of(
                        OrderViewer.customer(UUID.randomUUID()),
                        guest(null),
                        guest(TOKEN),
                        new OrderViewer(UUID.randomUUID(), TOKEN))) {
            assertThatThrownBy(() -> service(PLACED).get(NUMBER.value(), other))
                    .isInstanceOf(OrderNotFoundException.class);
        }
    }

    /** BD-15: signing in does not adopt guest orders; the browser that placed it still may look. */
    @Test
    void guestOrder_forASignedInCustomer_needsTheCookieToo() {
        when(orders.findByNumber(NUMBER)).thenReturn(Optional.of(order()));

        assertThatThrownBy(() -> service(PLACED).get(NUMBER.value(), OrderViewer.customer(LAN)))
                .isInstanceOf(OrderNotFoundException.class);
        assertThat(service(PLACED).get(NUMBER.value(), new OrderViewer(LAN, TOKEN))).isNotNull();
    }

    @Test
    void viewer_neverPrintsTheToken() {
        assertThat(new OrderViewer(LAN, TOKEN).toString()).doesNotContain(TOKEN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SS-26-1", "not-an-order", ""})
    void malformedNumber_isNotFound_withoutLookingUp(String number) {
        assertThatThrownBy(() -> service(PLACED).get(number, guest(TOKEN)))
                .isInstanceOf(OrderNotFoundException.class);
        verifyNoInteractions(orders);
    }

    private GetOrderService service(Instant now) {
        return new GetOrderService(
                new OrderAccess(orders, Clock.fixed(now, ZoneOffset.UTC)),
                new OrderRefunds(mock(RefundPaymentUseCase.class), refunds));
    }

    private static OrderViewer guest(String token) {
        return new OrderViewer(null, token);
    }

    private static Order order() {
        Order order = orderOf(null);
        order.grantGuestAccess(SecretTokens.hash(TOKEN));
        return order;
    }

    private static Order orderOf(UUID customerId) {
        return orderOf(customerId, PaymentMethod.COD);
    }

    private static Order orderOf(UUID customerId, PaymentMethod paymentMethod) {
        return Order.place(
                NUMBER,
                customerId,
                null,
                null,
                new Email("guest@example.com"),
                new ShippingAddress(
                        "Nguyen Van A", "0900000000", "1 Duong ABC", null, null, null, "Ha Noi"),
                List.of(
                        new OrderLine(
                                SKU,
                                "Evo Runner",
                                "Midnight Black",
                                "42",
                                "https://cdn.example/1.webp",
                                vnd(900_000),
                                2)),
                new OrderCharges(vnd(1_800_000), vnd(0), vnd(30_000), vnd(1_830_000)),
                paymentMethod,
                PLACED);
    }

    private static Money vnd(long amount) {
        return Money.ofMinor(amount, VND);
    }
}
