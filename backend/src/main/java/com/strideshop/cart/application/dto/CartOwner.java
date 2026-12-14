package com.strideshop.cart.application.dto;

import java.util.UUID;

/**
 * Người đang gọi, để tìm giỏ của họ (CART-05). Đã đăng nhập thì chỉ tính tài khoản, không nhìn tới
 * cookie. Chưa đăng nhập thì theo cookie, và chỉ mở được giỏ <b>chưa thuộc về ai</b> (M4 plan D-7).
 *
 * @param customerId tài khoản trong access token; {@code null} với khách vãng lai
 * @param guestCartId giá trị cookie {@code cart_id}; {@code null} khi chưa có
 */
public record CartOwner(UUID customerId, UUID guestCartId) {

    public static CartOwner guest(UUID guestCartId) {
        return new CartOwner(null, guestCartId);
    }

    public static CartOwner customer(UUID customerId) {
        return new CartOwner(customerId, null);
    }

    public boolean isSignedIn() {
        return customerId != null;
    }
}
