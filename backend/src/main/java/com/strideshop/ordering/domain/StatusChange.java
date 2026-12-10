package com.strideshop.ordering.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * One entry of the order status history (stored in {@code order_status_history}). {@code from} is
 * {@code null} only for the first entry, when the order is placed.
 */
public record StatusChange(OrderStatus from, OrderStatus to, Instant at, String note) {

  public StatusChange {
    Objects.requireNonNull(to, "to");
    Objects.requireNonNull(at, "at");
    note = note == null ? "" : note.strip();
  }
}
