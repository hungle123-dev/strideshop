package com.strideshop.pricing.domain.model;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.pricing.domain.exception.PromoCodeExhaustedException;
import com.strideshop.pricing.domain.exception.PromoCodeExpiredException;
import com.strideshop.pricing.domain.exception.PromoCodeInvalidException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Mã giảm giá nhập lúc checkout (FR-PROMO-01..03). Là aggregate riêng vì giữ bộ đếm số lần dùng.
 *
 * <p>{@link #redeem} giữ {@code usedCount <= maxUses} trong bộ nhớ; khi nhiều checkout đồng thời,
 * DB giữ cùng quy tắc bằng UPDATE có điều kiện (M6).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PromoCode extends AggregateRoot<UUID> {

    private static final Pattern FORMAT = Pattern.compile("[A-Z0-9_-]{3,20}");

    private UUID id;
    private String code;
    private DiscountType type;

    /** Chỉ dùng khi {@link DiscountType#PERCENT}. */
    private int percent;

    /** Chỉ dùng khi {@link DiscountType#FIXED}. */
    private Money amount;

    private PromoRules rules;
    private int usedCount;

    @Builder
    private static PromoCode rehydrate(
            UUID id,
            String code,
            DiscountType type,
            int percent,
            Money amount,
            PromoRules rules,
            int usedCount) {
        PromoCode promo = new PromoCode();
        promo.id = id;
        promo.code = code;
        promo.type = type;
        promo.percent = percent;
        promo.amount = amount;
        promo.rules = rules;
        promo.usedCount = usedCount;
        return promo;
    }

    public static PromoCode percentOff(String code, int percent, PromoRules rules) {
        if (percent < 1 || percent > 100) {
            throw new IllegalArgumentException("Percent must be 1..100: " + percent);
        }
        return create(code, DiscountType.PERCENT, percent, null, rules);
    }

    public static PromoCode amountOff(String code, Money amount, PromoRules rules) {
        Preconditions.requireNonNull(amount, "amount");
        if (amount.isZero()) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        return create(code, DiscountType.FIXED, 0, amount, rules);
    }

    private static PromoCode create(
            String code, DiscountType type, int percent, Money amount, PromoRules rules) {
        Preconditions.requireNonNull(code, "code");
        Preconditions.requireNonNull(rules, "rules");
        String normalized = code.strip().toUpperCase(Locale.ROOT);
        if (!FORMAT.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Promo code must be 3-20 chars [A-Z0-9_-]: " + code);
        }
        return PromoCode.builder()
                .id(UUID.randomUUID())
                .code(normalized)
                .type(type)
                .percent(percent)
                .amount(amount)
                .rules(rules)
                .build();
    }

    /** Ném lỗi giải thích vì sao mã không dùng được tại thời điểm {@code now}. */
    public void checkUsable(Instant now) {
        if (now.isBefore(rules.validFrom())) {
            throw new PromoCodeInvalidException("Promo code " + code + " is not active yet");
        }
        if (!now.isBefore(rules.validUntil())) {
            throw new PromoCodeExpiredException("Promo code " + code + " has expired");
        }
        if (usedCount >= rules.maxUses()) {
            throw new PromoCodeExhaustedException("Promo code " + code + " has no uses left");
        }
    }

    /**
     * Mã có giảm cho dòng này không: sản phẩm không bị loại khỏi khuyến mãi và nằm trong phạm vi.
     */
    public boolean appliesTo(PricedLine line) {
        return !line.promotionExcluded()
                && (rules.categoryIds().isEmpty()
                        || rules.categoryIds().contains(line.categoryId()));
    }

    /** Số tiền giảm trên phần được áp dụng; phần trăm làm tròn nửa lên, cố định thì không vượt. */
    public Money discountFor(Money eligibleAmount) {
        if (type == DiscountType.PERCENT) {
            long minor = Math.multiplyExact(eligibleAmount.amountMinor(), percent);
            return Money.ofMinor((minor + 50) / 100, eligibleAmount.currency());
        }
        return amount.isGreaterThan(eligibleAmount) ? eligibleAmount : amount;
    }

    /** Ghi nhận một lần dùng khi đơn có mã này được đặt. */
    public void redeem(Instant now) {
        checkUsable(now);
        usedCount++;
    }
}
