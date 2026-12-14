package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.ValidationException;

/**
 * Mật khẩu nằm trong danh sách phổ biến (FR-ACC-01): kẻ tấn công thử những mật khẩu này đầu tiên.
 */
public class PasswordTooCommonException extends ValidationException {

    public PasswordTooCommonException() {
        super("PASSWORD_TOO_COMMON", "This password is too common, please choose another one");
    }
}
