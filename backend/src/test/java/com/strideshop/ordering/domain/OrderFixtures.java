package com.strideshop.ordering.domain;

import com.strideshop.shared.domain.Email;
import com.strideshop.shared.domain.Money;
import com.strideshop.shared.domain.SkuId;
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

/** Test data builders for the ordering domain. */
final class OrderFixtures {

  static final Currency USD = Currency.getInstance("USD");
  static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

  private OrderFixtures() {}

  static Money usd(long cents) {
    return Money.ofMinor(cents, USD);
  }

  static OrderLine line(long unitPriceCents, int quantity) {
    return new OrderLine(
        SkuId.newId(),
        "Evo Runner 2",
        "Core Black",
        "42",
        "https://cdn.example/KK3189/1.webp",
        usd(unitPriceCents),
        quantity);
  }

  static ShippingAddress address() {
    return new ShippingAddress(
        "Nguyen Van A", "0901234567", "1 Le Loi", null, "Ben Nghe", "Quan 1", "Ho Chi Minh");
  }

  /** 2 x 100.00 + 1 x 50.00 = 250.00, discount 25.00, shipping 10.00 → total 235.00. */
  static NewOrder newOrder(PaymentMethod method) {
    List<OrderLine> lines = List.of(line(10_000, 2), line(5_000, 1));
    OrderCharges charges = new OrderCharges(usd(25_000), usd(2_500), usd(1_000), usd(23_500));
    return new NewOrder(
        OrderId.newId(),
        OrderNumber.of(2026, 1),
        UUID.randomUUID(),
        Email.of("buyer@example.com"),
        address(),
        lines,
        charges,
        method);
  }

  static Order placed(PaymentMethod method) {
    return Order.place(newOrder(method), NOW);
  }

  /** Drives a fresh order through valid transitions until it reaches {@code target}. */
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
        o.startProcessing(t);
        yield o;
      }
      case SHIPPED -> {
        Order o = orderIn(OrderStatus.PROCESSING);
        o.ship("VN123456789", t);
        yield o;
      }
      case DELIVERED -> {
        Order o = orderIn(OrderStatus.SHIPPED);
        o.deliver(t);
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
        o.cancel("changed mind", t);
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
