package com.strideshop.ordering.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;

/** Dữ liệu mẫu cho test của ordering. */
final class OrderFixtures {

    static final Currency USD = Currency.getInstance("USD");
    static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    /** Tài khoản staff đưa đơn qua các bước xử lý. */
    static final UUID STAFF = UUID.fromString("5a000000-0000-4000-8000-000000000001");

    static final UUID CART = UUID.fromString("c0000000-0000-4000-8000-000000000001");
    static final long CART_VERSION = 3;

    private OrderFixtures() {}

    static Money usd(long cents) {
        return Money.ofMinor(cents, USD);
    }

    static OrderLine line(long unitPriceCents, int quantity) {
        return new OrderLine(
                UUID.randomUUID(),
                "Evo Runner 2",
                "Midnight Black",
                "42",
                "https://cdn.example/TC3189/1.webp",
                usd(unitPriceCents),
                quantity);
    }

    static ShippingAddress address() {
        return new ShippingAddress(
                "Nguyen Van A",
                "0901234567",
                "1 Le Loi",
                null,
                "Ben Nghe",
                "Quan 1",
                "Ho Chi Minh");
    }

    /** Gom tham số của {@link Order#place} để test chỉ đổi đúng trường cần thử. */
    record OrderSpec(
            OrderNumber number,
            UUID customerId,
            Email email,
            ShippingAddress shippingAddress,
            List<OrderLine> lines,
            OrderCharges charges,
            PaymentMethod paymentMethod) {}

    static Order place(OrderSpec spec, Instant now) {
        return Order.place(
                spec.number(),
                spec.customerId(),
                CART,
                CART_VERSION,
                spec.email(),
                spec.shippingAddress(),
                spec.lines(),
                spec.charges(),
                spec.paymentMethod(),
                now);
    }

    /** 2 x 100.00 + 1 x 50.00 = 250.00, giảm 25.00, phí ship 10.00 → tổng 235.00. */
    static OrderSpec newOrder(PaymentMethod method) {
        List<OrderLine> lines = List.of(line(10_000, 2), line(5_000, 1));
        OrderCharges charges = new OrderCharges(usd(25_000), usd(2_500), usd(1_000), usd(23_500));
        return new OrderSpec(
                OrderNumber.of(2026, 1),
                UUID.randomUUID(),
                new Email("buyer@example.com"),
                address(),
                lines,
                charges,
                method);
    }

    static Order placed(PaymentMethod method) {
        return place(newOrder(method), NOW);
    }

    /** Đưa một đơn mới qua các chuyển trạng thái hợp lệ cho tới {@code target}. */
    static Order orderIn(OrderStatus target) {
        Instant t = NOW.plus(Duration.ofMinutes(1));
        return switch (target) {
            case PENDING_PAYMENT -> placed(PaymentMethod.CARD);
            case CONFIRMED_COD -> placed(PaymentMethod.COD);
            case PAID -> {
                Order o = placed(PaymentMethod.CARD);
                o.markPaid("pi_123", t);
                yield o;
            }
            case PROCESSING -> {
                Order o = orderIn(OrderStatus.PAID);
                o.startProcessing(STAFF, t);
                yield o;
            }
            case SHIPPED -> {
                Order o = orderIn(OrderStatus.PROCESSING);
                o.ship("VN123456789", STAFF, t);
                yield o;
            }
            case DELIVERED -> {
                Order o = orderIn(OrderStatus.SHIPPED);
                o.deliver(STAFF, t);
                yield o;
            }
            case RETURN_REQUESTED -> {
                Order o = orderIn(OrderStatus.DELIVERED);
                o.requestReturn("too small", t);
                yield o;
            }
            case RETURNED -> {
                Order o = orderIn(OrderStatus.RETURN_REQUESTED);
                o.markReturned(t);
                yield o;
            }
            case CANCELLED -> {
                Order o = placed(PaymentMethod.CARD);
                o.cancel("changed mind", null, t);
                yield o;
            }
            case EXPIRED -> {
                Order o = placed(PaymentMethod.CARD);
                o.expire(t);
                yield o;
            }
        };
    }
}
