package com.strideshop.ordering.application.dto;

import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;

import lombok.Builder;

/**
 * Một dòng của bản tính tiền checkout. Cũng là những gì đơn sẽ chụp lại khi đặt (FR-ORD-02).
 *
 * @param unitPrice giá hiệu lực hiện tại (giá sale nếu có)
 * @param imageUrl {@code null} khi colorway chưa có ảnh
 */
@Builder
public record CheckoutLineView(
        UUID skuId,
        String productName,
        String colorName,
        String sizeLabel,
        String imageUrl,
        MoneyView unitPrice,
        int quantity,
        MoneyView lineTotal) {}
