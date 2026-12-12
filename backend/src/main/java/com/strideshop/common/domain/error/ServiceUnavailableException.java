package com.strideshop.common.domain.error;

/**
 * Hệ thống bên ngoài mà request cần (cổng thanh toán…) tạm không trả lời (HTTP 503). Client thử lại
 * sau được; không phải lỗi của dữ liệu gửi lên.
 */
public abstract class ServiceUnavailableException extends DomainException {

    protected ServiceUnavailableException(String code, String message) {
        super(code, message);
    }
}
