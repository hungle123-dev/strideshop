package com.strideshop.ordering.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * Giỏ lúc đặt đơn không còn là giỏ khách đã xem ở báo giá (REV-07, U-1): tab khác vừa thêm, xóa hay
 * đổi size, hoặc vừa đặt chính giỏ này. Không đặt đơn, không giữ hàng. Client tải lại báo giá cho
 * khách xem rồi đặt lại.
 *
 * <p>Một cơ chế cho hai bài toán: khách đặt đúng giỏ đang nhìn, và hai tab không đặt cùng một giỏ
 * hai lần. Đặt đơn trừ hàng khỏi giỏ trong cùng transaction, nên giỏ đổi phiên bản; lần đặt thứ hai
 * từ phiên bản cũ thì gặp lỗi này.
 */
public class CartChangedException extends ResourceConflictException {

    public CartChangedException(UUID cartId) {
        super("CART_CHANGED", "Cart " + cartId + " changed since it was quoted");
    }
}
