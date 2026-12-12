package com.strideshop.payment.application.dto;

import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;

/**
 * Mở thanh toán cho đơn trả trực tuyến vừa đặt (ADR-0012).
 *
 * @param orderNumber mã đơn: gửi cổng làm metadata, dùng khi đối soát
 * @param amount tổng tiền của đơn
 */
public record OpenPaymentCommand(UUID orderId, String orderNumber, Money amount) {

    public OpenPaymentCommand {
        Preconditions.requireNonNull(orderId, "orderId");
        Preconditions.requireNotBlank(orderNumber, "orderNumber");
        Preconditions.requireNonNull(amount, "amount");
    }
}
