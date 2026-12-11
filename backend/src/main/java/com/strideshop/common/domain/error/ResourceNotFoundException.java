package com.strideshop.common.domain.error;

/** Không tìm thấy tài nguyên (HTTP 404). */
public abstract class ResourceNotFoundException extends DomainException {

    protected ResourceNotFoundException(String code, String message) {
        super(code, message);
    }
}
