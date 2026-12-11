package com.strideshop.pricing.domain.exception;

import com.strideshop.common.domain.error.ResourceConflictException;

public class PromoCodeExhaustedException extends ResourceConflictException {

    public PromoCodeExhaustedException(String message) {
        super("PROMO_CODE_EXHAUSTED", message);
    }
}
