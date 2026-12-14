package com.strideshop.common.domain.error;

/** Biết người gọi là ai nhưng họ không được phép làm việc này (HTTP 403). */
public abstract class ForbiddenException extends DomainException {

    protected ForbiddenException(String code, String message) {
        super(code, message);
    }
}
