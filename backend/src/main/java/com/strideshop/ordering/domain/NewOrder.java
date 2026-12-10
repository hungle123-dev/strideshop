package com.strideshop.ordering.domain;

import com.strideshop.shared.domain.Email;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Everything needed to place an order (parameter object for {@link Order#place}). {@code
 * customerId} is {@code null} for guest checkout (BD-02).
 */
public record NewOrder(
    OrderId id,
    OrderNumber number,
    UUID customerId,
    Email email,
    ShippingAddress shippingAddress,
    List<OrderLine> lines,
    OrderCharges charges,
    PaymentMethod paymentMethod) {

  public NewOrder {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(number, "number");
    Objects.requireNonNull(email, "email");
    Objects.requireNonNull(shippingAddress, "shippingAddress");
    Objects.requireNonNull(charges, "charges");
    Objects.requireNonNull(paymentMethod, "paymentMethod");
    lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
    if (lines.isEmpty()) {
      throw new IllegalArgumentException("An order needs at least one line");
    }
  }
}
