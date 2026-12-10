package com.strideshop.ordering.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Email;
import com.strideshop.shared.domain.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Aggregate root of the ordering module. Every status change goes through a business method here
 * and is checked against {@link OrderStatus}'s transition table, recorded in the history and, where
 * other modules care, raised as an {@link OrderEvent}.
 *
 * <p>Invariants: at least one line; {@code charges.subtotal == Σ line totals}; {@code charges} adds
 * up (see {@link OrderCharges}); a return can be requested only within {@link #RETURN_WINDOW} after
 * delivery.
 */
public final class Order {

  /** How long after delivery a return can be requested. */
  public static final Duration RETURN_WINDOW = Duration.ofDays(30);

  private final OrderId id;
  private final OrderNumber number;
  private final UUID customerId; // null = guest
  private final Email email;
  private final ShippingAddress shippingAddress;
  private final List<OrderLine> lines;
  private final OrderCharges charges;
  private final PaymentMethod paymentMethod;
  private final Instant placedAt;

  private OrderStatus status;
  private String paymentRef;
  private String trackingNo;
  private Instant deliveredAt;
  private boolean refundRequired;
  private final List<StatusChange> history = new ArrayList<>();
  private final List<OrderEvent> pendingEvents = new ArrayList<>();

  private Order(NewOrder spec, Instant now) {
    this.id = spec.id();
    this.number = spec.number();
    this.customerId = spec.customerId();
    this.email = spec.email();
    this.shippingAddress = spec.shippingAddress();
    this.lines = spec.lines();
    this.charges = spec.charges();
    this.paymentMethod = spec.paymentMethod();
    this.placedAt = Objects.requireNonNull(now, "now");
  }

  /** Places a new order: CARD orders wait for payment, COD orders are confirmed at once. */
  public static Order place(NewOrder spec, Instant now) {
    Objects.requireNonNull(spec, "spec");
    Money linesTotal =
        spec.lines().stream()
            .map(OrderLine::lineTotal)
            .reduce(Money.zero(spec.charges().subtotal().currency()), Money::plus);
    if (!linesTotal.equals(spec.charges().subtotal())) {
      throw new DomainException(
          "ORDER_TOTAL_MISMATCH",
          "Subtotal " + spec.charges().subtotal() + " does not match lines total " + linesTotal);
    }

    Order order = new Order(spec, now);
    order.status = OrderStatus.PENDING_PAYMENT;
    order.history.add(new StatusChange(null, OrderStatus.PENDING_PAYMENT, now, "placed"));
    order.pendingEvents.add(
        new OrderEvent.OrderPlaced(order.id, order.number, order.paymentMethod, now));
    if (spec.paymentMethod() == PaymentMethod.COD) {
      order.transitionTo(OrderStatus.CONFIRMED_COD, now, "cash on delivery");
    }
    return order;
  }

  /** Payment provider confirmed the payment (FR-CHK-07). */
  public void markPaid(String paymentRef, Instant now) {
    String ref = requireText(paymentRef, "paymentRef");
    transitionTo(OrderStatus.PAID, now, "payment " + ref);
    this.paymentRef = ref;
    pendingEvents.add(new OrderEvent.OrderPaid(id, ref, now));
  }

  /** Reservation timed out before payment (FR-CHK-04). */
  public void expire(Instant now) {
    transitionTo(OrderStatus.EXPIRED, now, "reservation expired");
  }

  /**
   * Customer cancels before processing starts (FR-ORD-06). A card order that was already paid must
   * be refunded; a COD order has not been paid yet.
   */
  public void cancel(String reason, Instant now) {
    OrderStatus previous = status;
    transitionTo(OrderStatus.CANCELLED, now, reason);
    this.refundRequired = previous == OrderStatus.PAID;
    pendingEvents.add(new OrderEvent.OrderCancelled(id, previous, refundRequired, now));
  }

  public void startProcessing(Instant now) {
    transitionTo(OrderStatus.PROCESSING, now, "picking");
  }

  public void ship(String trackingNo, Instant now) {
    String tracking = requireText(trackingNo, "trackingNo");
    transitionTo(OrderStatus.SHIPPED, now, "tracking " + tracking);
    this.trackingNo = tracking;
  }

  public void deliver(Instant now) {
    transitionTo(OrderStatus.DELIVERED, now, "delivered");
    this.deliveredAt = now;
    pendingEvents.add(new OrderEvent.OrderDelivered(id, now));
  }

  public void requestReturn(String reason, Instant now) {
    if (status == OrderStatus.DELIVERED && !now.isBefore(deliveredAt.plus(RETURN_WINDOW))) {
      throw new DomainException(
          "RETURN_WINDOW_EXPIRED",
          "Returns are accepted within " + RETURN_WINDOW.toDays() + " days of delivery");
    }
    transitionTo(OrderStatus.RETURN_REQUESTED, now, reason);
  }

  /** Returned goods were received. The customer paid (card, or cash on delivery), so refund. */
  public void markReturned(Instant now) {
    transitionTo(OrderStatus.RETURNED, now, "returned");
    this.refundRequired = true;
    pendingEvents.add(new OrderEvent.OrderReturned(id, now));
  }

  /** Returns the events raised since the last call, and forgets them. */
  public List<OrderEvent> pullEvents() {
    List<OrderEvent> events = List.copyOf(pendingEvents);
    pendingEvents.clear();
    return events;
  }

  private void transitionTo(OrderStatus target, Instant now, String note) {
    Objects.requireNonNull(now, "now");
    if (!status.canTransitionTo(target)) {
      throw new InvalidOrderTransitionException(status, target);
    }
    history.add(new StatusChange(status, target, now, note));
    status = target;
  }

  private static String requireText(String value, String name) {
    Objects.requireNonNull(value, name);
    if (value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return value.strip();
  }

  public OrderId id() {
    return id;
  }

  public OrderNumber number() {
    return number;
  }

  public Optional<UUID> customerId() {
    return Optional.ofNullable(customerId);
  }

  public Email email() {
    return email;
  }

  public ShippingAddress shippingAddress() {
    return shippingAddress;
  }

  public List<OrderLine> lines() {
    return lines;
  }

  public OrderCharges charges() {
    return charges;
  }

  public PaymentMethod paymentMethod() {
    return paymentMethod;
  }

  public Instant placedAt() {
    return placedAt;
  }

  public OrderStatus status() {
    return status;
  }

  public Optional<String> paymentRef() {
    return Optional.ofNullable(paymentRef);
  }

  public Optional<String> trackingNo() {
    return Optional.ofNullable(trackingNo);
  }

  public Optional<Instant> deliveredAt() {
    return Optional.ofNullable(deliveredAt);
  }

  public boolean isRefundRequired() {
    return refundRequired;
  }

  public List<StatusChange> history() {
    return Collections.unmodifiableList(history);
  }
}
