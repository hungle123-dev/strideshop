package com.strideshop.pricing.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.Set;
import java.util.UUID;

import com.strideshop.common.domain.model.Money;

/** Dữ liệu mẫu cho test của pricing. */
public final class PricingFixtures {

    public static final Currency USD = Currency.getInstance("USD");
    public static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    public static final UUID SHOES = UUID.fromString("00000000-0000-0000-0000-000000000001");
    public static final UUID APPAREL = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private PricingFixtures() {}

    public static Money usd(long cents) {
        return Money.ofMinor(cents, USD);
    }

    public static PricedLine shoe(long unitCents, int qty) {
        return new PricedLine(UUID.randomUUID(), SHOES, usd(unitCents), qty, false);
    }

    public static PricedLine apparel(long unitCents, int qty) {
        return new PricedLine(UUID.randomUUID(), APPAREL, usd(unitCents), qty, false);
    }

    public static PricedLine excluded(long unitCents, int qty) {
        return new PricedLine(UUID.randomUUID(), SHOES, usd(unitCents), qty, true);
    }

    /** Hiệu lực từ hôm qua tới 30 ngày sau, 100 lượt, không giá tối thiểu, mọi danh mục. */
    public static PromoRules openRules() {
        return new PromoRules(
                NOW.minus(Duration.ofDays(1)),
                NOW.plus(Duration.ofDays(30)),
                100,
                usd(0),
                Set.of());
    }

    public static PromoRules rules(int maxUses, long minOrderCents, Set<UUID> categories) {
        return new PromoRules(
                NOW.minus(Duration.ofDays(1)),
                NOW.plus(Duration.ofDays(30)),
                maxUses,
                usd(minOrderCents),
                categories);
    }
}
