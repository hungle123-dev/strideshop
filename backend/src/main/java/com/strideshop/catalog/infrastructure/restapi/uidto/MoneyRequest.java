package com.strideshop.catalog.infrastructure.restapi.uidto;

import java.util.Currency;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import com.strideshop.common.domain.model.Money;

/** Giá admin nhập, cùng dạng với tiền API trả ra. Cả cửa hàng dùng một loại tiền (BD-05). */
public record MoneyRequest(
        @NotNull @Positive @Max(1_000_000_000) Long amount,
        @NotNull @Pattern(regexp = "VND", message = "must be VND") String currency) {

    Money toDomain() {
        return Money.ofMinor(amount, Currency.getInstance(currency));
    }
}
