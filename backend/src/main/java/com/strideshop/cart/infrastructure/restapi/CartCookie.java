package com.strideshop.cart.infrastructure.restapi;

import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Cookie định danh giỏ guest (FR-CART-03, D-7): HttpOnly để JavaScript không đọc được, {@code
 * SameSite=Lax}, 30 ngày, đặt lại ở mỗi lần thêm nên hạn tính từ lần mua gần nhất. Trình duyệt gửi
 * kèm vì frontend gọi API cùng domain qua proxy (docs/07 §5).
 */
@Component
public class CartCookie {

    public static final String NAME = "cart_id";
    static final Duration MAX_AGE = Duration.ofDays(30);

    /** Bật khi chạy sau HTTPS (staging, M5); local là HTTP nên mặc định tắt. */
    @Value("${strideshop.cart.cookie-secure:false}")
    private boolean secure;

    /** Giá trị cookie sai định dạng coi như chưa có giỏ (BD-07), không báo lỗi. */
    public UUID read(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public ResponseCookie issue(UUID cartId) {
        return ResponseCookie.from(NAME, cartId.toString())
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(MAX_AGE)
                .build();
    }
}
