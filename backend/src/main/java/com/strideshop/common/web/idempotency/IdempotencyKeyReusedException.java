package com.strideshop.common.web.idempotency;

import com.strideshop.common.domain.error.UnprocessableException;

/**
 * Cùng {@code Idempotency-Key} nhưng body khác lần trước: không biết client muốn gì nên từ chối.
 */
public class IdempotencyKeyReusedException extends UnprocessableException {

    public IdempotencyKeyReusedException() {
        super(
                "IDEMPOTENCY_KEY_REUSED",
                "This Idempotency-Key was already used with a different request body");
    }
}
