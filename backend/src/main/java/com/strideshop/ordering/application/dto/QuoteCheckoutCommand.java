package com.strideshop.ordering.application.dto;

import java.util.UUID;

import com.strideshop.ordering.domain.model.ShippingMethod;

/**
 * @param cartId giỏ của khách (cookie {@code cart_id}); {@code null} khi chưa có giỏ
 */
public record QuoteCheckoutCommand(UUID cartId, ShippingMethod shippingMethod) {}
