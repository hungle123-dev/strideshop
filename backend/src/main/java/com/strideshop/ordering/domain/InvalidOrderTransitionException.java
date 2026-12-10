package com.strideshop.ordering.domain;

import com.strideshop.shared.domain.DomainException;

/** The requested status change is not allowed from the current status. Maps to HTTP 409. */
public class InvalidOrderTransitionException extends DomainException {

  private final OrderStatus from;
  private final OrderStatus to;

  public InvalidOrderTransitionException(OrderStatus from, OrderStatus to) {
    super("ORDER_INVALID_TRANSITION", "Cannot change order status from " + from + " to " + to);
    this.from = from;
    this.to = to;
  }

  public OrderStatus from() {
    return from;
  }

  public OrderStatus to() {
    return to;
  }
}
