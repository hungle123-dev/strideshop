package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;
import com.strideshop.ordering.domain.model.PaymentStatus;

import lombok.Getter;

/** Đổi trạng thái {@code Payment} trái vòng đời ở docs/03 §4.2, ví dụ hoàn tiền khi chưa thu. */
@Getter
public class InvalidPaymentTransitionException extends ResourceConflictException {

    private final PaymentStatus from;
    private final PaymentStatus to;

    public InvalidPaymentTransitionException(PaymentStatus from, PaymentStatus to) {
        super(
                "PAYMENT_INVALID_TRANSITION",
                "Cannot change payment status from " + from + " to " + to);
        this.from = from;
        this.to = to;
    }
}
