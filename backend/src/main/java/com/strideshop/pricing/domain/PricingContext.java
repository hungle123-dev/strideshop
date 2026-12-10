package com.strideshop.pricing.domain;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Input of a price calculation. {@code promoCode} is {@code null} when the customer entered none
 * (use {@link #promo()}).
 */
public record PricingContext(
    List<PricedLine> lines, boolean member, PromoCode promoCode, Instant now, Currency currency) {

  public PricingContext {
    Objects.requireNonNull(now, "now");
    Objects.requireNonNull(currency, "currency");
    lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
    if (lines.isEmpty()) {
      throw new IllegalArgumentException("Nothing to price: no lines");
    }
    for (PricedLine line : lines) {
      if (!line.unitPrice().currency().equals(currency)) {
        throw new IllegalArgumentException(
            "Line " + line.skuId() + " is priced in " + line.unitPrice().currency());
      }
    }
  }

  public Optional<PromoCode> promo() {
    return Optional.ofNullable(promoCode);
  }
}
