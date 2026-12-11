package com.strideshop.pricing.domain.model;

import java.util.Currency;

import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;

import lombok.Getter;

/**
 * Kết quả tính giá: {@code total = subtotal - discount + shippingFee}, với {@code discount <=
 * subtotal}. Các rule ghi dần vào một {@link Accumulator} rồi gọi {@link Accumulator#build()}.
 */
@Getter
public class PriceBreakdown {

    private final Money subtotal;
    private final Money discount;
    private final Money shippingFee;
    private final Money total;

    /** {@code null} khi không áp mã nào. */
    private final String appliedPromoCode;

    private PriceBreakdown(Accumulator acc) {
        this.subtotal = acc.subtotal;
        this.discount = acc.cappedDiscount();
        this.shippingFee = acc.shippingFee;
        this.total = subtotal.minus(discount).plus(shippingFee);
        this.appliedPromoCode = acc.appliedPromoCode;
    }

    @Override
    public String toString() {
        return "PriceBreakdown[subtotal=%s, discount=%s, shipping=%s, total=%s]"
                .formatted(subtotal, discount, shippingFee, total);
    }

    /** Bộ cộng dồn mà các {@code PricingRule} ghi vào theo thứ tự. */
    public static class Accumulator {

        @Getter private Money subtotal;
        private Money discount;
        private Money shippingFee;
        private String appliedPromoCode;

        public Accumulator(Currency currency) {
            Preconditions.requireNonNull(currency, "currency");
            this.subtotal = Money.zero(currency);
            this.discount = Money.zero(currency);
            this.shippingFee = Money.zero(currency);
        }

        public Accumulator subtotal(Money value) {
            this.subtotal = Preconditions.requireNonNull(value, "subtotal");
            return this;
        }

        /** Giảm giá từ nhiều rule cộng dồn; khi build thì tổng bị chặn ở subtotal. */
        public Accumulator addDiscount(Money value) {
            this.discount = discount.plus(value);
            return this;
        }

        public Accumulator shippingFee(Money value) {
            this.shippingFee = Preconditions.requireNonNull(value, "shippingFee");
            return this;
        }

        public Accumulator appliedPromoCode(String code) {
            this.appliedPromoCode = code;
            return this;
        }

        /** Subtotal trừ các khoản giảm tới lúc này (không âm). */
        public Money discountedSubtotal() {
            return subtotal.minus(cappedDiscount());
        }

        public PriceBreakdown build() {
            return new PriceBreakdown(this);
        }

        private Money cappedDiscount() {
            return discount.isGreaterThan(subtotal) ? subtotal : discount;
        }
    }
}
