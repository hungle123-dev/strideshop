package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ServiceUnavailableException;

/**
 * Đặt lại từ một giỏ mà đơn trước của giỏ đó chưa chắc nhận được tiền hay không: cổng đang xử lý,
 * cổng lỗi, hoặc khách vừa bắt đầu trả (BD-09, BD-10). Đơn mới chưa được tạo; khách thử lại sau ít
 * phút.
 */
public class PreviousOrderPaymentPendingException extends ServiceUnavailableException {

    public PreviousOrderPaymentPendingException(String orderNumber) {
        super(
                "PREVIOUS_ORDER_PAYMENT_PENDING",
                "The payment of the previous order "
                        + orderNumber
                        + " from this cart is not settled yet; try again shortly");
    }
}
