package com.strideshop.ordering.application.dto;

import java.util.List;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.domain.model.ShippingMethod;

/**
 * Bản tính tiền checkout, tính hoàn toàn ở server (FR-CHK-09, FR-CHK-10).
 *
 * @param cartVersion phiên bản giỏ đã đọc ra {@code lines}; client gửi lại khi đặt đơn (REV-07,
 *     B-3)
 */
public record CheckoutQuoteView(
        List<CheckoutLineView> lines,
        ShippingMethod shippingMethod,
        MoneyView subtotal,
        MoneyView discount,
        MoneyView shippingFee,
        MoneyView total,
        Long cartVersion) {}
