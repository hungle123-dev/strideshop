package com.strideshop.pricing.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Money;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Discount code entered at checkout (FR-PROMO-01..03). Aggregate root of its own: it owns the usage
 * counter.
 *
 * <p>{@link #redeem} enforces {@code usedCount <= maxUses} in memory; under concurrent checkouts
 * the database enforces the same rule with a conditional UPDATE (M6).
 */
public final class PromoCode {

  private static final Pattern FORMAT = Pattern.compile("[A-Z0-9_-]{3,20}");

  private final String code;
  private final DiscountType type;
  private final int percent; // PERCENT only
  private final Money amount; // FIXED only
  private final PromoRules rules;
  private int usedCount;

  private PromoCode(String code, DiscountType type, int percent, Money amount, PromoRules rules) {
    Objects.requireNonNull(code, "code");
    String normalized = code.strip().toUpperCase(Locale.ROOT);
    if (!FORMAT.matcher(normalized).matches()) {
      throw new IllegalArgumentException("Promo code must be 3-20 chars [A-Z0-9_-]: " + code);
    }
    this.code = normalized;
    this.type = type;
    this.percent = percent;
    this.amount = amount;
    this.rules = Objects.requireNonNull(rules, "rules");
  }

  public static PromoCode percentOff(String code, int percent, PromoRules rules) {
    if (percent < 1 || percent > 100) {
      throw new IllegalArgumentException("Percent must be 1..100: " + percent);
    }
    return new PromoCode(code, DiscountType.PERCENT, percent, null, rules);
  }

  public static PromoCode amountOff(String code, Money amount, PromoRules rules) {
    Objects.requireNonNull(amount, "amount");
    if (amount.isZero()) {
      throw new IllegalArgumentException("Amount must be positive");
    }
    return new PromoCode(code, DiscountType.FIXED, 0, amount, rules);
  }

  /** Throws a {@link DomainException} explaining why the code cannot be used at {@code now}. */
  public void checkUsable(Instant now) {
    if (now.isBefore(rules.validFrom())) {
      throw new DomainException("PROMO_CODE_INVALID", "Promo code " + code + " is not active yet");
    }
    if (!now.isBefore(rules.validUntil())) {
      throw new DomainException("PROMO_CODE_EXPIRED", "Promo code " + code + " has expired");
    }
    if (usedCount >= rules.maxUses()) {
      throw new DomainException("PROMO_CODE_EXHAUSTED", "Promo code " + code + " has no uses left");
    }
  }

  /** Whether the code discounts this line: not excluded from promotions, and in scope. */
  public boolean appliesTo(PricedLine line) {
    return !line.promotionExcluded()
        && (rules.categoryIds().isEmpty() || rules.categoryIds().contains(line.categoryId()));
  }

  /** Discount on the eligible amount; percent rounds half up, fixed is capped at the amount. */
  public Money discountFor(Money eligibleAmount) {
    if (type == DiscountType.PERCENT) {
      long minor = Math.multiplyExact(eligibleAmount.amountMinor(), percent);
      return Money.ofMinor((minor + 50) / 100, eligibleAmount.currency());
    }
    return amount.isGreaterThan(eligibleAmount) ? eligibleAmount : amount;
  }

  /** Records one use when an order with this code is placed. */
  public void redeem(Instant now) {
    checkUsable(now);
    usedCount++;
  }

  public String code() {
    return code;
  }

  public DiscountType type() {
    return type;
  }

  public PromoRules rules() {
    return rules;
  }

  public int usedCount() {
    return usedCount;
  }
}
