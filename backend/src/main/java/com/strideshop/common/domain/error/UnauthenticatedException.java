package com.strideshop.common.domain.error;

/** Chưa biết người gọi là ai: chưa đăng nhập, sai mật khẩu, phiên đã kết thúc (HTTP 401). */
public abstract class UnauthenticatedException extends DomainException {

    protected UnauthenticatedException(String code, String message) {
        super(code, message);
    }
}
