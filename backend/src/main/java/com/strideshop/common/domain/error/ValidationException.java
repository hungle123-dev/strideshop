package com.strideshop.common.domain.error;

/** Lỗi dữ liệu đầu vào vi phạm quy tắc nghiệp vụ (HTTP 400). */
public abstract class ValidationException extends DomainException {

    protected ValidationException(String code, String message) {
        super(code, message);
    }
}
