package com.strideshop.ordering.application.dto;

import java.time.Instant;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

/**
 * Một đơn trong danh sách đơn của tôi (FR-ORD-04).
 *
 * @param productName tên của dòng hàng đầu tiên, để khách nhận ra đơn
 * @param imageUrl ảnh của dòng hàng đầu tiên
 * @param totalQuantity tổng số đơn vị của cả đơn
 */
public record OrderSummaryView(
        String orderNumber,
        OrderStatus status,
        PaymentMethod paymentMethod,
        Instant placedAt,
        MoneyView total,
        String productName,
        String imageUrl,
        int totalQuantity) {}
