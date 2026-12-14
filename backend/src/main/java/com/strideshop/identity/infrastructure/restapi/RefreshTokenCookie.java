package com.strideshop.identity.infrastructure.restapi;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.strideshop.common.web.CookieValues;
import com.strideshop.identity.domain.model.Session;

/**
 * Cookie giữ refresh token (docs/08 §1). {@code HttpOnly}: JavaScript không đọc được, kể cả khi
 * trang bị chèn mã độc. {@code Path}: chỉ gửi cho các API đăng nhập, không gửi kèm mọi request.
 * {@code SameSite=Strict}: trang web khác không kéo theo được.
 */
@Component
public class RefreshTokenCookie {

    public static final String NAME = "refresh_token";
    static final String PATH = "/api/v1/auth";

    @Value(CookieValues.SECURE_PROPERTY)
    private boolean secure;

    ResponseCookie issue(String token) {
        return cookie(token, Session.LIFETIME);
    }

    /** Bảo trình duyệt xóa cookie: cùng tên, cùng path, hết hạn ngay. */
    ResponseCookie clear() {
        return cookie("", Duration.ZERO);
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build();
    }
}
