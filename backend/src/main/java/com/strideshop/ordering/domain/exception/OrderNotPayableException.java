package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * Xin thanh toán thẻ cho đơn không còn chờ trả tiền: đơn COD, đã trả, đã hết hạn hoặc đã hủy. Hết
 * hạn thì khách đặt lại từ giỏ (BD-14).
 */
public class OrderNotPayableException extends ResourceConflictException {

    public OrderNotPayableException(String orderNumber) {
        super("ORDER_NOT_PAYABLE", "Order " + orderNumber + " is not waiting for a card payment");
    }
}
