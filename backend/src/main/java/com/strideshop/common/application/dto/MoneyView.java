package com.strideshop.common.application.dto;

import com.strideshop.common.domain.model.Money;

/** Tiền trả ra API (docs/06 §1): số nguyên đơn vị nhỏ nhất kèm mã tiền, ví dụ 2500000 VND. */
public record MoneyView(long amount, String currency) {

    /** {@code null} vào thì {@code null} ra, cho các giá tuỳ chọn như giá sale. */
    public static MoneyView from(Money money) {
        return money == null
                ? null
                : new MoneyView(money.amountMinor(), money.currency().getCurrencyCode());
    }
}
