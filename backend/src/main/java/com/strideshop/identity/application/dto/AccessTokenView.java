package com.strideshop.identity.application.dto;

import java.time.Duration;

/**
 * @param value JWT đã ký, client gửi lại ở header {@code Authorization: Bearer …}
 * @param lifetime còn dùng được bao lâu kể từ lúc cấp
 */
public record AccessTokenView(String value, Duration lifetime) {

    /** Ai có chuỗi này là gọi được API thay người dùng: không để lọt vào log. */
    @Override
    public String toString() {
        return "AccessTokenView[***]";
    }
}
