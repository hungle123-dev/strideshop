package com.strideshop.common.web;

import java.security.Principal;
import java.util.UUID;

/** Đọc tài khoản đang gọi ở những API mà khách vãng lai cũng dùng được (giỏ, checkout). */
public final class SignedInAccount {

    private SignedInAccount() {}

    /**
     * Id tài khoản trong access token đã kiểm chữ ký; {@code null} khi chưa đăng nhập.
     *
     * @param caller tham số {@code Principal} của controller, do Spring Security đặt
     */
    public static UUID idOf(Principal caller) {
        return caller == null ? null : UUID.fromString(caller.getName());
    }
}
