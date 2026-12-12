package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ServiceUnavailableException;

/**
 * Cổng thanh toán lỗi hoặc không trả lời kịp. Đơn và lượt giữ hàng vẫn còn: khách thử lại để lấy
 * PaymentIntent, không cần đặt lại đơn.
 */
public class PaymentProviderUnavailableException extends ServiceUnavailableException {

    public PaymentProviderUnavailableException(String orderNumber, Throwable cause) {
        super(
                "PAYMENT_PROVIDER_UNAVAILABLE",
                "Payment provider is not available for order " + orderNumber + "; try again");
        initCause(cause);
    }
}
