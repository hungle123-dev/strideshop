package com.strideshop.identity.application.port.driven;

import com.strideshop.common.domain.model.Email;

/**
 * Gửi link đặt lại mật khẩu. Chạy trên thread khác, nơi gọi không chờ, gửi lỗi thì chỉ ghi log:
 * khách không nhận được email thì xin lại. Gọi <b>sau</b> khi link đã commit, nếu không khách có
 * thể mở link trước khi DB biết nó.
 */
public interface PasswordResetMailPort {

    /**
     * @param token token gốc; adapter ghép thành link, không ghi nó ra log
     */
    void sendResetLink(Email to, String token);
}
