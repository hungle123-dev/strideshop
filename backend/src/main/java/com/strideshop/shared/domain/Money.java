package com.strideshop.shared.domain;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;

/**
 * Non-negative amount of money in the smallest currency unit (cents for USD, dong for VND).
 *
 * <p>Stored as {@code long} to avoid floating point rounding errors (BD-05). All arithmetic
 * requires the same currency and fails loudly on overflow.
 */
public record Money(long amountMinor, Currency currency) implements Comparable<Money> {

  public Money {
    Objects.requireNonNull(currency, "currency");
    if (amountMinor < 0) {
      throw new IllegalArgumentException("Money cannot be negative: " + amountMinor);
    }
  }

  public static Money ofMinor(long amountMinor, Currency currency) {
    return new Money(amountMinor, currency);
  }

  public static Money zero(Currency currency) {
    return new Money(0, currency);
  }

  public Money plus(Money other) {
    requireSameCurrency(other);
    return new Money(Math.addExact(amountMinor, other.amountMinor), currency);
  }

  /** Throws if the result would be negative. */
  public Money minus(Money other) {
    requireSameCurrency(other);
    return new Money(Math.subtractExact(amountMinor, other.amountMinor), currency);
  }

  public Money times(int factor) {
    if (factor < 0) {
      throw new IllegalArgumentException("Factor cannot be negative: " + factor);
    }
    return new Money(Math.multiplyExact(amountMinor, factor), currency);
  }

  public boolean isZero() {
    return amountMinor == 0;
  }

  public boolean isGreaterThan(Money other) {
    return compareTo(other) > 0;
  }

  public boolean isLessThan(Money other) {
    return compareTo(other) < 0;
  }

  /**
   * Percentage this (sale) price is below {@code listPrice}, rounded half up (FR-CAT-08). E.g. list
   * 110, sale 66 → 40. This price must not exceed {@code listPrice}.
   */
  public int discountPercentFrom(Money listPrice) {
    requireSameCurrency(listPrice);
    if (listPrice.isZero()) {
      throw new IllegalArgumentException("List price must be positive");
    }
    if (amountMinor > listPrice.amountMinor) {
      throw new IllegalArgumentException(
          "Price " + this + " is above list price " + listPrice + ": no discount to show");
    }
    long diff = listPrice.amountMinor - amountMinor;
    // round(diff * 100 / list) using integer math, half up: (diff*200 + list) / (2*list)
    return (int)
        ((Math.multiplyExact(diff, 200) + listPrice.amountMinor)
            / Math.multiplyExact(listPrice.amountMinor, 2));
  }

  @Override
  public int compareTo(Money other) {
    requireSameCurrency(other);
    return Long.compare(amountMinor, other.amountMinor);
  }

  @Override
  public String toString() {
    BigDecimal major = BigDecimal.valueOf(amountMinor, currency.getDefaultFractionDigits());
    return major.toPlainString() + " " + currency.getCurrencyCode();
  }

  private void requireSameCurrency(Money other) {
    Objects.requireNonNull(other, "other");
    if (!currency.equals(other.currency)) {
      throw new IllegalArgumentException(
          "Cannot combine different currency: " + currency + " vs " + other.currency);
    }
  }
}
