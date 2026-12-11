package com.strideshop.pricing.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

public class PromoCodeInvalidException extends ValidationException {

    public PromoCodeInvalidException(String message) {
        super("PROMO_CODE_INVALID", message);
    }
}
