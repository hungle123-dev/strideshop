package com.strideshop.pricing.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class PromoCodeExpiredException extends ValidationException {

    public PromoCodeExpiredException(String message) {
        super("PROMO_CODE_EXPIRED", message);
    }
}
