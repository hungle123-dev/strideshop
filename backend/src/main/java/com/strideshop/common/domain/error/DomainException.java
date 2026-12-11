package com.strideshop.common.domain.error;

import lombok.Getter;

/**
 * Gốc của mọi lỗi nghiệp vụ. {@code code} là mã ổn định trả ra API (docs/06 §3), ví dụ {@code
 * INSUFFICIENT_STOCK}. Exception mới kế thừa một trong ba nhánh con để suy ra HTTP status: {@link
 * ValidationException} (400), {@link ResourceNotFoundException} (404), {@link
 * ResourceConflictException} (409).
 */
@Getter
public abstract class DomainException extends RuntimeException {

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }
}
