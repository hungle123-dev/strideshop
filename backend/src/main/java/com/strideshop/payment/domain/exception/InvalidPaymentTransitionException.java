package com.strideshop.payment.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

import lombok.Getter;

/**
 * Đổi trạng thái thanh toán hoặc lần thử trái vòng đời ở docs/03 §4.2, ví dụ hoàn tiền khi chưa
 * thu.
 */
@Getter
public class InvalidPaymentTransitionException extends ResourceConflictException {

    private final String from;
    private final String to;

    public InvalidPaymentTransitionException(String subject, Enum<?> from, Enum<?> to) {
        super(
                "PAYMENT_INVALID_TRANSITION",
                "Cannot change " + subject + " from " + from + " to " + to);
        this.from = from.name();
        this.to = to.name();
    }
}
