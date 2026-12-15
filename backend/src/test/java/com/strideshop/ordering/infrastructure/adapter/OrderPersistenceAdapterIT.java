package com.strideshop.ordering.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.domain.exception.CartAlreadyOrderedException;
import com.strideshop.ordering.domain.exception.CheckoutInProgressException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderCharges;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.StatusChange;
import com.strideshop.support.IntegrationTest;

/** ORD-03: {@link Order} round-trips through PostgreSQL; history is appended, never rewritten. */
@IntegrationTest
@Transactional
class OrderPersistenceAdapterIT {

    private static final Currency VND = Currency.getInstance("VND");
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final UUID CART = UUID.fromString("c0000000-0000-4000-8000-000000000002");
    private static final AtomicLong NEXT_VERSION = new AtomicLong(1_000);

    @Autowired OrderPersistenceAdapter orders;
    @Autowired OrderNumberSequenceAdapter orderNumbers;
    @Autowired EntityManager entityManager;

    @Test
    void placedOrder_roundTrips_withSnapshotLinesAndHistory() {
        Order placed = place(PaymentMethod.COD);

        orders.save(placed);
        entityManager.flush();
        entityManager.clear();
        Order loaded = orders.findByNumber(placed.getNumber()).orElseThrow();

        assertThat(loaded)
                .usingRecursiveComparison()
                .ignoringFields("domainEvents")
                .isEqualTo(placed);
        assertThat(loaded.getHistory())
                .extracting(StatusChange::to)
                .containsExactly(OrderStatus.PENDING_PAYMENT, OrderStatus.CONFIRMED_COD);
    }

    @Test
    void statusChange_isAppendedToHistory() {
        Order order = orders.save(place(PaymentMethod.CARD));
        order.markPaid("pi_123", NOW.plusSeconds(60));

        orders.save(order);
        entityManager.flush();
        entityManager.clear();
        Order loaded = orders.findByNumber(order.getNumber()).orElseThrow();

        assertThat(loaded.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(loaded.getPaymentRef()).isEqualTo("pi_123");
        assertThat(loaded.getHistory())
                .extracting(StatusChange::from, StatusChange::to)
                .containsExactly(
                        tuple(null, OrderStatus.PENDING_PAYMENT),
                        tuple(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID));
    }

    @Test
    void orderNumbers_areUniqueAndCarryTheYear() {
        var first = orderNumbers.next();
        var second = orderNumbers.next();

        assertThat(first).isNotEqualTo(second);
        assertThat(first.value()).matches("SS-\\d{4}-\\d{6}");
        assertThat(second.value()).isGreaterThan(first.value()); // fixed width: text order works
    }

    /**
     * ORD-11, D-10: a second live order from the same state of a cart is refused by the database
     * itself, whatever the code above it checked.
     */
    @Test
    void secondLiveOrder_ofTheSameCartVersion_isCartAlreadyOrdered() {
        orders.save(place(PaymentMethod.COD, 7));

        Order again = place(PaymentMethod.COD, 7);
        assertThatThrownBy(() -> orders.save(again))
                .isInstanceOfSatisfying(
                        CartAlreadyOrderedException.class,
                        e -> assertThat(e.getCode()).isEqualTo("CART_ALREADY_ORDERED"));
    }

    @Test
    void cancelledOrder_letsTheSameCartVersionBeOrderedAgain() {
        Order first = orders.save(place(PaymentMethod.COD, 8));
        first.cancelByCustomer(NOW.plusSeconds(60));
        orders.save(first);

        Order again = orders.save(place(PaymentMethod.COD, 8));

        assertThat(again.getStatus()).isEqualTo(OrderStatus.CONFIRMED_COD);
    }

    @Test
    void anotherCartVersion_isAnotherOrder() {
        orders.save(place(PaymentMethod.COD, 9));

        Order next = orders.save(place(PaymentMethod.COD, 10));

        assertThat(next.getCartVersion()).isEqualTo(10);
    }

    /**
     * Two card orders of one state break both unique indexes. PostgreSQL checks them in the order
     * they were created, so the answer stays the REV-02 one the web already handles.
     */
    @Test
    void twoPendingCardOrders_ofTheSameCartVersion_stayCheckoutInProgress() {
        orders.save(place(PaymentMethod.CARD, 11));

        Order again = place(PaymentMethod.CARD, 11);
        assertThatThrownBy(() -> orders.save(again))
                .isInstanceOf(CheckoutInProgressException.class);
    }

    private Order place(PaymentMethod paymentMethod) {
        return place(paymentMethod, NEXT_VERSION.incrementAndGet());
    }

    private Order place(PaymentMethod paymentMethod, long cartVersion) {
        Money unit = Money.ofMinor(900_000, VND);
        return Order.place(
                orderNumbers.next(),
                null,
                CART,
                cartVersion,
                new Email("guest@example.com"),
                new ShippingAddress(
                        "Nguyen Van A", "0900000000", "1 Duong ABC", "", "", "", "Ha Noi"),
                List.of(
                        new OrderLine(
                                UUID.randomUUID(),
                                "Evo Runner",
                                "Midnight Black",
                                "42",
                                "https://cdn.example/1.webp",
                                unit,
                                2)),
                new OrderCharges(
                        unit.times(2),
                        Money.zero(VND),
                        Money.ofMinor(30_000, VND),
                        Money.ofMinor(1_830_000, VND)),
                paymentMethod,
                NOW);
    }
}
