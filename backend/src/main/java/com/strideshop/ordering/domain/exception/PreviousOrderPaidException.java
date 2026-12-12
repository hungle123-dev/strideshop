package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * Đặt lại từ một giỏ mà đơn thẻ trước của giỏ đó hóa ra đã được trả (BD-09): đơn trước được ghi
 * nhận {@code PAID}, đơn mới không được tạo để khách không mua hai lần.
 */
public class PreviousOrderPaidException extends ResourceConflictException {

    public PreviousOrderPaidException(String orderNumber) {
        super(
                "PREVIOUS_ORDER_PAID",
                "The previous order " + orderNumber + " from this cart has just been paid");
    }
}
