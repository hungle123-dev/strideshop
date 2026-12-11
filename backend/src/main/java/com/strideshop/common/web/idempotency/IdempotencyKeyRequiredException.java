package com.strideshop.common.web.idempotency;

import com.strideshop.common.domain.error.ValidationException;

/** Endpoint đòi {@code Idempotency-Key} (UUID) mà request thiếu hoặc gửi sai định dạng. */
public class IdempotencyKeyRequiredException extends ValidationException {

    public IdempotencyKeyRequiredException() {
        super("IDEMPOTENCY_KEY_REQUIRED", "Header Idempotency-Key (a UUID) is required");
    }
}
