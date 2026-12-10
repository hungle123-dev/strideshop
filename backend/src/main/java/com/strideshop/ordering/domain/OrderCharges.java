package com.strideshop.ordering.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Money;
import java.util.Objects;

/**
 * Money breakdown of an order, computed by the pricing module and checked here (FR-CHK-09).
 * Invariant: {@code discount <= subtotal} and {@code total = subtotal - discount + shippingFee}.
 */
public record OrderCharges(Money subtotal, Money discount, Money shippingFee, Money total) {

  public OrderCharges {
    Objects.requireNonNull(subtotal, "subtotal");
    Objects.requireNonNull(discount, "discount");
    Objects.requireNonNull(shippingFee, "shippingFee");
    Objects.requireNonNull(total, "total");
    if (discount.isGreaterThan(subtotal)) {
      throw new DomainException(
          "ORDER_TOTAL_MISMATCH", "Discount " + discount + " exceeds subtotal " + subtotal);
    }
    Money expected = subtotal.minus(discount).plus(shippingFee);
    if (!expected.equals(total)) {
      throw new DomainException(
          "ORDER_TOTAL_MISMATCH", "Total " + total + " should be " + expected);
    }
  }
}
