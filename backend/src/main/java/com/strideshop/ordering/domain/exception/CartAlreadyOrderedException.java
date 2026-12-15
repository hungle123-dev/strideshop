package com.strideshop.ordering.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * Giỏ, đúng ở phiên bản này, đã thành một đơn còn hiệu lực (ORD-11, TD-18, M4 plan D-10): thường là
 * hai tab cùng bấm "Đặt hàng", tab tới sau thua ràng buộc {@code uk_orders_cart_version}. Không có
 * đơn mới, hàng không bị giữ hai lần. Khách xem đơn vừa đặt ở tab kia; muốn mua tiếp thì giỏ phải
 * đổi trước (hàng đã mua tự rời giỏ ngay sau khi đặt).
 */
public class CartAlreadyOrderedException extends ResourceConflictException {

    public CartAlreadyOrderedException(UUID cartId) {
        super("CART_ALREADY_ORDERED", "Cart " + cartId + " has already been ordered in this state");
    }
}
