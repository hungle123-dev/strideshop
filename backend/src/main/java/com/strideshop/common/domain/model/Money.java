package com.strideshop.common.domain.model;

import java.math.BigDecimal;
import java.util.Currency;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Số tiền không âm, lưu theo đơn vị nhỏ nhất (xu với USD, đồng với VND) bằng {@code long} để tránh
 * sai số làm tròn (BD-05). Mọi phép tính yêu cầu cùng loại tiền và báo lỗi khi tràn số.
 */
public record Money(long amountMinor, Currency currency) implements Comparable<Money> {

    public Money {
        Preconditions.requireNonNull(currency, "currency");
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

    /** Ném lỗi nếu kết quả âm. */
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
     * Giá này (giá sale) thấp hơn {@code listPrice} bao nhiêu phần trăm, làm tròn nửa lên
     * (FR-CAT-08). Ví dụ list 110, sale 66 → 40.
     */
    public int discountPercentFrom(Money listPrice) {
        requireSameCurrency(listPrice);
        if (listPrice.isZero()) {
            throw new IllegalArgumentException("List price must be positive");
        }
        if (amountMinor > listPrice.amountMinor) {
            throw new IllegalArgumentException(
                    "Price "
                            + this
                            + " is above list price "
                            + listPrice
                            + ": no discount to show");
        }
        long diff = listPrice.amountMinor - amountMinor;
        // round(diff * 100 / list), làm tròn nửa lên bằng số nguyên: (diff*200 + list) / (2*list)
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
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "Cannot combine different currency: " + currency + " vs " + other.currency);
        }
    }
}
