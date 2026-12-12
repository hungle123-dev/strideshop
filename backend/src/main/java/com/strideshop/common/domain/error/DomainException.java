package com.strideshop.common.domain.error;

import java.util.Map;

import lombok.Getter;

/**
 * Gốc của mọi lỗi nghiệp vụ. {@code code} là mã ổn định trả ra API (docs/06 §3), ví dụ {@code
 * INSUFFICIENT_STOCK}. Exception mới kế thừa một trong năm nhánh con để suy ra HTTP status: {@link
 * ValidationException} (400), {@link ResourceNotFoundException} (404), {@link
 * ResourceConflictException} (409), {@link UnprocessableException} (422), {@link
 * ServiceUnavailableException} (503).
 */
@Getter
public abstract class DomainException extends RuntimeException {

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * Dữ liệu thêm cho client, thành thuộc tính cùng cấp với {@code code} trong problem+json (ví dụ
     * danh sách SKU thiếu hàng). Mặc định không có.
     */
    public Map<String, Object> details() {
        return Map.of();
    }
}
