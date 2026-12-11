package com.strideshop.pricing.domain.model;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;

import com.strideshop.common.domain.util.Preconditions;

/** Đầu vào của một lần tính giá. {@code promoCode} là {@code null} khi khách không nhập mã. */
public record PricingContext(
        List<PricedLine> lines,
        boolean member,
        PromoCode promoCode,
        Instant now,
        Currency currency) {

    public PricingContext {
        Preconditions.requireNonNull(now, "now");
        Preconditions.requireNonNull(currency, "currency");
        Preconditions.requireNonNull(lines, "lines");
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Nothing to price: no lines");
        }
        lines = List.copyOf(lines);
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
