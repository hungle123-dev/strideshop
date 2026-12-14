package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.ForbiddenException;

/** Đã đăng nhập nhưng vai trò không được gọi API này. */
public class AccessForbiddenException extends ForbiddenException {

    public AccessForbiddenException() {
        super("FORBIDDEN", "You are not allowed to do this");
    }
}
