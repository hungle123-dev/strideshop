package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.Money;
import java.util.Currency;
import java.util.Objects;
import java.util.Optional;

/**
 * Result of a price calculation: {@code total = subtotal - discount + shippingFee}, with {@code
 * discount <= subtotal}. Built by the rules through a {@link Builder}.
 */
public final class PriceBreakdown {

  private final Money subtotal;
  private final Money discount;
  private final Money shippingFee;
  private final Money total;
  private final String appliedPromoCode;

  private PriceBreakdown(Builder b) {
    this.subtotal = b.subtotal;
    this.discount = b.cappedDiscount();
    this.shippingFee = b.shippingFee;
    this.total = subtotal.minus(discount).plus(shippingFee);
    this.appliedPromoCode = b.appliedPromoCode;
  }

  public Money subtotal() {
    return subtotal;
  }

  public Money discount() {
    return discount;
  }

  public Money shippingFee() {
    return shippingFee;
  }

  public Money total() {
    return total;
  }

  public Optional<String> appliedPromoCode() {
    return Optional.ofNullable(appliedPromoCode);
  }

  @Override
  public String toString() {
    return "PriceBreakdown[subtotal=%s, discount=%s, shipping=%s, total=%s]"
        .formatted(subtotal, discount, shippingFee, total);
  }

  /** Mutable accumulator that {@link PricingRule}s write into, in order. */
  public static final class Builder {
    private Money subtotal;
    private Money discount;
    private Money shippingFee;
    private String appliedPromoCode;

    public Builder(Currency currency) {
      Objects.requireNonNull(currency, "currency");
      this.subtotal = Money.zero(currency);
      this.discount = Money.zero(currency);
      this.shippingFee = Money.zero(currency);
    }

    public Builder subtotal(Money value) {
      this.subtotal = Objects.requireNonNull(value, "subtotal");
      return this;
    }

    /** Discounts from several rules add up; the total is capped at the subtotal on build. */
    public Builder addDiscount(Money value) {
      this.discount = discount.plus(value);
      return this;
    }

    public Builder shippingFee(Money value) {
      this.shippingFee = Objects.requireNonNull(value, "shippingFee");
      return this;
    }

    public Builder appliedPromoCode(String code) {
      this.appliedPromoCode = code;
      return this;
    }

    public Money subtotal() {
      return subtotal;
    }

    /** Subtotal minus the discounts so far (never below zero). */
    public Money discountedSubtotal() {
      return subtotal.minus(cappedDiscount());
    }

    private Money cappedDiscount() {
      return discount.isGreaterThan(subtotal) ? subtotal : discount;
    }

    public PriceBreakdown build() {
      return new PriceBreakdown(this);
    }
  }
}
