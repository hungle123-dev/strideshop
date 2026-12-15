package com.strideshop.identity.application.dto;

import com.strideshop.identity.domain.model.RawPassword;

/**
 * @param token token gốc lấy từ link trong email
 */
public record ResetPasswordCommand(String token, RawPassword newPassword) {

    /** Token là chìa khóa đổi mật khẩu: in ra log là ai đọc log cũng đổi được. */
    @Override
    public String toString() {
        return "ResetPasswordCommand[***]";
    }
}
