package com.strideshop.payment.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

/**
 * Xin trả tiền cho đơn mà thanh toán đã hết nhận: đã trả, hoặc đơn vừa hết hạn hay bị thay
 * (ADR-0012). Hết hạn thì khách đặt lại từ giỏ (BD-14).
 */
public class PaymentClosedException extends ResourceConflictException {

    public PaymentClosedException(String orderNumber) {
        super("PAYMENT_CLOSED", "Payment of order " + orderNumber + " no longer accepts attempts");
    }
}
