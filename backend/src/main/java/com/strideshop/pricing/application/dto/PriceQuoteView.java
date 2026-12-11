package com.strideshop.pricing.application.dto;

import com.strideshop.common.application.dto.MoneyView;

/** Kết quả tính giá: {@code total = subtotal - discount + shippingFee} (FR-CHK-09). */
public record PriceQuoteView(
        MoneyView subtotal, MoneyView discount, MoneyView shippingFee, MoneyView total) {}
