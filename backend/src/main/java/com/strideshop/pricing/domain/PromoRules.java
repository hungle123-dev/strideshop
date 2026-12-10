package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.Money;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Conditions of a promo code (FR-PROMO-01): validity window {@code [validFrom, validUntil)},
 * maximum number of uses, minimum order amount, and category scope (empty = every category).
 */
public record PromoRules(
    Instant validFrom,
    Instant validUntil,
    int maxUses,
    Money minOrderAmount,
    Set<UUID> categoryIds) {

  public PromoRules {
    Objects.requireNonNull(validFrom, "validFrom");
    Objects.requireNonNull(validUntil, "validUntil");
    Objects.requireNonNull(minOrderAmount, "minOrderAmount");
    if (!validFrom.isBefore(validUntil)) {
      throw new IllegalArgumentException("validFrom must be before validUntil");
    }
    if (maxUses < 1) {
      throw new IllegalArgumentException("maxUses must be positive: " + maxUses);
    }
    categoryIds = Set.copyOf(Objects.requireNonNull(categoryIds, "categoryIds"));
  }
}
