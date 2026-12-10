package com.strideshop.cart.domain;

import java.util.Objects;
import java.util.UUID;

public record CartId(UUID value) {

  public CartId {
    Objects.requireNonNull(value, "value");
  }

  public static CartId newId() {
    return new CartId(UUID.randomUUID());
  }
}
