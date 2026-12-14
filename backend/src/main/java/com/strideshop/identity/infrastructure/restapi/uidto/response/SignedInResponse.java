package com.strideshop.identity.infrastructure.restapi.uidto.response;

import com.strideshop.identity.application.dto.SignedInView;

/**
 * Không có refresh token: nó chỉ đi trong cookie {@code HttpOnly}.
 *
 * @param expiresIn access token còn dùng được bao nhiêu giây
 */
public record SignedInResponse(String accessToken, long expiresIn, AccountResponse account) {

    public static SignedInResponse from(SignedInView view) {
        return new SignedInResponse(
                view.accessToken().value(),
                view.accessToken().lifetime().toSeconds(),
                AccountResponse.from(view.account()));
    }

    @Override
    public String toString() {
        return "SignedInResponse[***]";
    }
}
