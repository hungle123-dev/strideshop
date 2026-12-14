package com.strideshop.ordering.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.domain.model.ShippingMethod;

/** Không có dòng hàng hay giá: server lấy từ giỏ và tự tính (FR-CHK-09). */
public record QuoteCheckoutRequest(@NotNull ShippingMethod shippingMethod) {

    public QuoteCheckoutCommand toCommand(UUID customerId, UUID cartId) {
        return new QuoteCheckoutCommand(customerId, cartId, shippingMethod);
    }
}
