package com.strideshop.ordering.application.dto;

import java.time.Instant;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

/**
 * Một đơn trong danh sách của staff (ORD-10): đủ để biết đơn của ai, bao nhiêu món, đang ở đâu.
 *
 * @param recipientName tên người nhận trên địa chỉ giao hàng
 * @param totalQuantity tổng số đơn vị của cả đơn
 */
public record StaffOrderSummaryView(
        String orderNumber,
        OrderStatus status,
        PaymentMethod paymentMethod,
        Instant placedAt,
        MoneyView total,
        String email,
        String recipientName,
        int totalQuantity) {}
