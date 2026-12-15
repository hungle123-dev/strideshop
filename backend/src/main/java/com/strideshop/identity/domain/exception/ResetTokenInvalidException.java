package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

/**
 * Link đặt lại mật khẩu không dùng được: không có, đã dùng, đã hết hạn, hoặc đã có link mới hơn.
 * Một mã chung cho mọi lý do: lý do nào thì khách cũng chỉ làm được một việc, là xin link mới.
 */
public class ResetTokenInvalidException extends ValidationException {

    public ResetTokenInvalidException() {
        super(
                "RESET_TOKEN_INVALID",
                "This password reset link is invalid or has expired, please ask for a new one");
    }
}
