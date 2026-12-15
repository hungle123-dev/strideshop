package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ServiceUnavailableException;

/**
 * Khách huỷ đơn thẻ còn chờ tiền, mà chưa chắc tiền có về hay không: cổng đang xử lý, cổng lỗi,
 * hoặc khách vừa mở bước trả tiền (ORD-09, BD-10). Đơn chưa đổi gì; khách thử lại sau ít phút.
 */
public class PaymentNotSettledException extends ServiceUnavailableException {

    public PaymentNotSettledException(String orderNumber) {
        super(
                "PAYMENT_NOT_SETTLED",
                "The payment of order "
                        + orderNumber
                        + " is not settled yet; try cancelling again shortly");
    }
}
