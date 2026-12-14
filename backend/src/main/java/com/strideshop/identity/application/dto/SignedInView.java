package com.strideshop.identity.application.dto;

/**
 * Kết quả đăng nhập hoặc đổi token: luôn là <b>một cặp</b> token mới.
 *
 * @param refreshToken token gốc, chỉ xuất hiện ở đây một lần để đặt vào cookie; DB giữ bản băm
 */
public record SignedInView(AccessTokenView accessToken, String refreshToken, AccountView account) {

    @Override
    public String toString() {
        return "SignedInView[account=" + account.id() + "]";
    }
}
