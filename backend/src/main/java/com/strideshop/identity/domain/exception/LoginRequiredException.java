package com.strideshop.identity.domain.exception;

import com.strideshop.common.domain.error.UnauthenticatedException;

/** API cần đăng nhập mà access token thiếu, giả hoặc đã hết hạn. */
public class LoginRequiredException extends UnauthenticatedException {

    public LoginRequiredException() {
        super("UNAUTHENTICATED", "Sign in to continue");
    }
}
