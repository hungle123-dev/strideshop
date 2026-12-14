package com.strideshop.ordering.application.dto;

import java.util.UUID;

import com.strideshop.ordering.domain.model.ShippingMethod;

/**
 * @param cartId giỏ của khách, lấy từ {@code CartQueryUseCase.findId}; {@code null} khi chưa có
 */
public record QuoteCheckoutCommand(UUID cartId, ShippingMethod shippingMethod) {}
