package com.strideshop.ordering.domain;

import java.time.Instant;

/**
 * Things that happened to an order and that other modules react to (docs/03 §3). Collected by
 * {@link Order} and published after the transaction commits (outbox from M6).
 */
public sealed interface OrderEvent {

  OrderId orderId();

  Instant occurredAt();

  record OrderPlaced(OrderId orderId, OrderNumber number, Instant occurredAt)
      implements OrderEvent {}

  record OrderPaid(OrderId orderId, String paymentRef, Instant occurredAt) implements OrderEvent {}

  record OrderCancelled(OrderId orderId, boolean refundRequired, Instant occurredAt)
      implements OrderEvent {}

  record OrderDelivered(OrderId orderId, Instant occurredAt) implements OrderEvent {}
}
