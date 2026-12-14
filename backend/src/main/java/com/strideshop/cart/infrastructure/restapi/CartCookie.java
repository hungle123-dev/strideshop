package com.strideshop.cart.infrastructure.restapi;

import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.strideshop.common.web.CookieValues;

/**
 * Cookie định danh giỏ guest (FR-CART-03, D-7): HttpOnly để JavaScript không đọc được, {@code
 * SameSite=Lax}, 30 ngày, đặt lại ở mỗi lần thêm nên hạn tính từ lần mua gần nhất. Trình duyệt gửi
 * kèm vì frontend gọi API cùng domain qua proxy (docs/07 §5).
 */
@Component
public class CartCookie {

    public static final String NAME = CookieValues.CART_ID;
    static final Duration MAX_AGE = Duration.ofDays(30);

    /** Bật khi chạy sau HTTPS (staging, M5); local là HTTP nên mặc định tắt. */
    @Value(CookieValues.SECURE_PROPERTY)
    private boolean secure;

    /** Giá trị cookie sai định dạng coi như chưa có giỏ (BD-07), không báo lỗi. */
    public UUID read(String raw) {
        return CookieValues.parseUuid(raw);
    }

    public ResponseCookie issue(UUID cartId) {
        return cookie(cartId.toString(), MAX_AGE);
    }

    /** Bảo trình duyệt xóa cookie: giỏ đã vào tài khoản (M4 plan D-7). */
    public ResponseCookie clear() {
        return cookie("", Duration.ZERO);
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
