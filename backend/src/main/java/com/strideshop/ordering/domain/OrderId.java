package com.strideshop.ordering.domain;

import java.util.Objects;
import java.util.UUID;

/** Technical identity of an order. Customers see {@link OrderNumber} instead. */
public record OrderId(UUID value) {

  public OrderId {
    Objects.requireNonNull(value, "value");
  }

  public static OrderId newId() {
    return new OrderId(UUID.randomUUID());
  }
}
