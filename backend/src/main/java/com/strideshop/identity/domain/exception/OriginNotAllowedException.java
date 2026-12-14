package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.ForbiddenException;

/** Request dùng cookie đăng nhập nhưng đến từ một trang web khác (chống CSRF). */
public class OriginNotAllowedException extends ForbiddenException {

    public OriginNotAllowedException() {
        super("ORIGIN_NOT_ALLOWED", "This request came from another website");
    }
}
