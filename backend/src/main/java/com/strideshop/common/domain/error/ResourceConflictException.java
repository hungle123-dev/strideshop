package com.strideshop.common.domain.error;

/** Xung đột với trạng thái hiện tại (HTTP 409). */
public abstract class ResourceConflictException extends DomainException {

    protected ResourceConflictException(String code, String message) {
        super(code, message);
    }
}
