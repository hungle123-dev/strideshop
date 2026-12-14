package com.strideshop.ordering.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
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

    private Order place(PaymentMethod paymentMethod) {
        Money unit = Money.ofMinor(900_000, VND);
        return Order.place(
                orderNumbers.next(),
                null,
                CART,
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
