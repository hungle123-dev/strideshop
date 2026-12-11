package com.strideshop.cart.application.port.driving;

import java.util.List;
import java.util.UUID;

import com.strideshop.cart.application.dto.CartItemView;
import com.strideshop.cart.application.dto.CartView;

/** {@code cartId} {@code null}, sai hoặc giỏ đã mất đều đọc ra giỏ rỗng (BD-07). */
public interface CartQueryUseCase {

    CartView get(UUID cartId);

    /** Tổng số đơn vị trong giỏ cho mini-cart (FR-CART-06). */
    int count(UUID cartId);

    /**
     * Các dòng giỏ theo thứ tự thêm, chưa ghép tên hay giá: checkout tự lấy giá hiện tại từ catalog
     * (ORD-02). Giỏ rỗng hoặc không có thì danh sách rỗng.
     */
    List<CartItemView> items(UUID cartId);
}
