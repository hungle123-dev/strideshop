package com.strideshop.ordering.domain.exception;

import java.util.UUID;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * Hai lần đặt đơn thẻ cùng lúc từ một giỏ (hai tab, hai {@code Idempotency-Key}): lần tới sau thua
 * ràng buộc {@code uk_orders_pending_cart} (BD-09, mỗi giỏ một đơn chờ trả tiền). Không có đơn mới,
 * hàng không bị giữ hai lần; khách xem đơn vừa đặt ở tab kia hoặc tải lại rồi đặt lại.
 */
public class CheckoutInProgressException extends ResourceConflictException {

    public CheckoutInProgressException(UUID cartId) {
        super(
                "CHECKOUT_IN_PROGRESS",
                "Another order from cart " + cartId + " is being placed; reload and try again");
    }
}
