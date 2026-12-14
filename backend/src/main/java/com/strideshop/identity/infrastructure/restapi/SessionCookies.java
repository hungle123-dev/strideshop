package com.strideshop.identity.infrastructure.restapi;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.strideshop.common.web.CookieValues;
import com.strideshop.identity.domain.model.Session;

/**
 * Hai cookie của một phiên, luôn đặt và xóa cùng nhau (docs/08 §1):
 *
 * <ul>
 *   <li>{@value #REFRESH_TOKEN} là bí mật. {@code HttpOnly}: JavaScript không đọc được, kể cả khi
 *       trang bị chèn mã độc. {@code Path}: chỉ gửi cho các API đăng nhập.
 *   <li>{@value #SIGNED_IN} chỉ để trang web biết có phiên mà đổi token (WEB-12, M4 plan D-5): nó
 *       không thấy cookie kia. JavaScript đọc được nên không chứa dữ liệu gì, và <b>không API nào
 *       được tin nó</b>: ai cũng tự đặt được.
 * </ul>
 *
 * {@code SameSite=Strict}: trang web khác không kéo theo được.
 */
@Component
public class SessionCookies {

    static final String REFRESH_TOKEN = "refresh_token";
    static final String SIGNED_IN = "signed_in";

    @Value(CookieValues.SECURE_PROPERTY)
    private boolean secure;

    /** Giá trị của hai header {@code Set-Cookie}. */
    String[] issue(String refreshToken) {
        return cookies(refreshToken, "1", Session.LIFETIME);
    }

    /** Bảo trình duyệt xóa cookie: cùng tên, cùng path, hết hạn ngay. */
    String[] clear() {
        return cookies("", "", Duration.ZERO);
    }

    private String[] cookies(String refreshToken, String signedIn, Duration maxAge) {
        return new String[] {
            cookie(REFRESH_TOKEN, refreshToken, maxAge)
                    .httpOnly(true)
                    .path("/api/v1/auth")
                    .build()
                    .toString(),
            cookie(SIGNED_IN, signedIn, maxAge).path("/").build().toString()
        };
    }

    private ResponseCookie.ResponseCookieBuilder cookie(
            String name, String value, Duration maxAge) {
        return ResponseCookie.from(name, value).secure(secure).sameSite("Strict").maxAge(maxAge);
    }
}
