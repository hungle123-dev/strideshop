package com.strideshop.ordering.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Order lifecycle (docs/03-domain-model.md §4). The allowed transitions live in one table so the
 * rules can be read — and tested — in one place.
 */
public enum OrderStatus {
  PENDING_PAYMENT,
  CONFIRMED_COD,
  PAID,
  PROCESSING,
  SHIPPED,
  DELIVERED,
  RETURN_REQUESTED,
  RETURNED,
  CANCELLED,
  EXPIRED;

  private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED =
      Map.of(
          PENDING_PAYMENT, EnumSet.of(PAID, CONFIRMED_COD, EXPIRED, CANCELLED),
          CONFIRMED_COD, EnumSet.of(PROCESSING, CANCELLED),
          PAID, EnumSet.of(PROCESSING, CANCELLED),
          PROCESSING, EnumSet.of(SHIPPED),
          SHIPPED, EnumSet.of(DELIVERED),
          DELIVERED, EnumSet.of(RETURN_REQUESTED),
          RETURN_REQUESTED, EnumSet.of(RETURNED));

  public boolean canTransitionTo(OrderStatus next) {
    return ALLOWED.getOrDefault(this, Set.of()).contains(next);
  }

  /** No transition leaves this status. */
  public boolean isTerminal() {
    return !ALLOWED.containsKey(this);
  }
}
