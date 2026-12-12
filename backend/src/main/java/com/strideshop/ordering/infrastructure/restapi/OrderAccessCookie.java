package com.strideshop.ordering.infrastructure.restapi;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.strideshop.common.web.CookieValues;
import com.strideshop.ordering.domain.model.Order;

/**
 * Cookie {@code order_access} (M3 plan D-10): cho trình duyệt vừa đặt đơn mở lại trang xác nhận mà
 * không cần đăng nhập. HttpOnly, {@code SameSite=Lax}, chỉ gửi cho {@code /api/v1/checkout/orders},
 * sống {@link Order#GUEST_ACCESS_WINDOW}. Đặt đơn mới ghi đè cookie cũ: chỉ đơn mới nhất xem được.
 */
@Component
public class OrderAccessCookie {

    public static final String NAME = "order_access";
    static final String PATH = "/api/v1/checkout/orders";
    static final Duration MAX_AGE = Order.GUEST_ACCESS_WINDOW;

    /** Bật khi chạy sau HTTPS (staging, M5), như cookie giỏ. */
    @Value(CookieValues.SECURE_PROPERTY)
    private boolean secure;

    public ResponseCookie issue(String token) {
        return ResponseCookie.from(NAME, token)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path(PATH)
                .maxAge(MAX_AGE)
                .build();
    }
}
