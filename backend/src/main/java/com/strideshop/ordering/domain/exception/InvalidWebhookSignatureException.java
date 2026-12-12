package com.strideshop.ordering.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

/**
 * Webhook không chứng minh được là do cổng thanh toán gửi: thiếu header {@code Stripe-Signature},
 * chữ ký sai, quá cũ, hoặc server chưa cấu hình secret (FR-CHK-07). Trả 400 trước khi đụng DB.
 */
public class InvalidWebhookSignatureException extends ValidationException {

    public InvalidWebhookSignatureException(String reason) {
        super("INVALID_WEBHOOK_SIGNATURE", "Webhook signature rejected: " + reason);
    }
}
