package com.strideshop.ordering.domain;

import java.time.Instant;

/**
 * Things that happened to an order and that other modules react to (docs/03 §3). Collected by
 * {@link Order} and published after the transaction commits (outbox from M6), where each event also
 * gets an {@code eventId} for idempotent consumers.
 *
 * <p>Stock: a CARD order commits its reservation on {@link OrderPaid}; a COD order commits it on
 * {@link OrderPlaced} with {@code paymentMethod == COD}. {@link OrderCancelled#previousStatus()}
 * tells inventory whether to release the hold ({@code PENDING_PAYMENT}) or restock ({@code PAID},
 * {@code CONFIRMED_COD}).
 */
public sealed interface OrderEvent {

  OrderId orderId();

  Instant occurredAt();

  record OrderPlaced(
      OrderId orderId, OrderNumber number, PaymentMethod paymentMethod, Instant occurredAt)
      implements OrderEvent {}

  record OrderPaid(OrderId orderId, String paymentRef, Instant occurredAt) implements OrderEvent {}

  record OrderCancelled(
      OrderId orderId, OrderStatus previousStatus, boolean refundRequired, Instant occurredAt)
      implements OrderEvent {}

  record OrderDelivered(OrderId orderId, Instant occurredAt) implements OrderEvent {}

  /** Goods came back: inventory restocks, payment refunds. */
  record OrderReturned(OrderId orderId, Instant occurredAt) implements OrderEvent {}
}
