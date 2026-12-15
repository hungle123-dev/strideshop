package com.strideshop.ordering.application.dto;

import java.util.List;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.domain.model.ShippingMethod;

/**
 * Bản tính tiền checkout, tính hoàn toàn ở server (FR-CHK-09, FR-CHK-10).
 *
 * @param cartVersion phiên bản giỏ đã đọc ra {@code lines} (ORD-11); chỉ đặt đơn dùng, không trả ra
 *     API
 */
public record CheckoutQuoteView(
        List<CheckoutLineView> lines,
        ShippingMethod shippingMethod,
        MoneyView subtotal,
        MoneyView discount,
        MoneyView shippingFee,
        MoneyView total,
        Long cartVersion) {}
