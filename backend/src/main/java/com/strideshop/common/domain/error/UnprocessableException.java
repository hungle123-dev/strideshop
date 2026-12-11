package com.strideshop.common.domain.error;

/**
 * Request đúng cú pháp nhưng mâu thuẫn với một request trước đó, không xử lý được (HTTP 422), ví dụ
 * dùng lại {@code Idempotency-Key} với body khác (docs/06 §3).
 */
public abstract class UnprocessableException extends DomainException {

    protected UnprocessableException(String code, String message) {
        super(code, message);
    }
}
