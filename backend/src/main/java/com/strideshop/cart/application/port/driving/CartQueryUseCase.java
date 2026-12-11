package com.strideshop.cart.application.port.driving;

import java.util.UUID;

import com.strideshop.cart.application.dto.CartView;

/** {@code cartId} {@code null}, sai hoặc giỏ đã mất đều đọc ra giỏ rỗng (BD-07). */
public interface CartQueryUseCase {

    CartView get(UUID cartId);

    /** Tổng số đơn vị trong giỏ cho mini-cart (FR-CART-06). */
    int count(UUID cartId);
}
