package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ResourceNotFoundException;

/**
 * Không có đơn, hoặc người hỏi không được xem đơn đó. Hai trường hợp cùng một lỗi để không ai dò
 * được mã đơn nào có thật (M3 plan D-10).
 */
public class OrderNotFoundException extends ResourceNotFoundException {

    public OrderNotFoundException(String orderNumber) {
        super("ORDER_NOT_FOUND", "Order " + orderNumber + " not found");
    }
}
