package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.Money;
import com.strideshop.shared.domain.SkuId;
import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.Set;
import java.util.UUID;

final class PricingFixtures {

  static final Currency USD = Currency.getInstance("USD");
  static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
  static final UUID SHOES = UUID.fromString("00000000-0000-0000-0000-000000000001");
  static final UUID APPAREL = UUID.fromString("00000000-0000-0000-0000-000000000002");

  private PricingFixtures() {}

  static Money usd(long cents) {
    return Money.ofMinor(cents, USD);
  }

  static PricedLine shoe(long unitCents, int qty) {
    return new PricedLine(SkuId.newId(), SHOES, usd(unitCents), qty, false);
  }

  static PricedLine apparel(long unitCents, int qty) {
    return new PricedLine(SkuId.newId(), APPAREL, usd(unitCents), qty, false);
  }

  static PricedLine excluded(long unitCents, int qty) {
    return new PricedLine(SkuId.newId(), SHOES, usd(unitCents), qty, true);
  }

  /** Valid from yesterday to in 30 days, 100 uses, no minimum, all categories. */
  static PromoRules openRules() {
    return new PromoRules(
        NOW.minus(Duration.ofDays(1)), NOW.plus(Duration.ofDays(30)), 100, usd(0), Set.of());
  }

  static PromoRules rules(int maxUses, long minOrderCents, Set<UUID> categories) {
    return new PromoRules(
        NOW.minus(Duration.ofDays(1)),
        NOW.plus(Duration.ofDays(30)),
        maxUses,
        usd(minOrderCents),
        categories);
  }
}
