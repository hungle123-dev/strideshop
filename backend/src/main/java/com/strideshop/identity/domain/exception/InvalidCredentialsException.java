package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.UnauthenticatedException;

/**
 * Đăng nhập sai. Cố ý không nói sai email hay sai mật khẩu: nói ra là lộ email nào có tài khoản.
 */
public class InvalidCredentialsException extends UnauthenticatedException {

    public InvalidCredentialsException() {
        super("INVALID_CREDENTIALS", "Email or password is incorrect");
    }
}
