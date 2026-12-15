package com.strideshop.identity.application.port.driving;

import com.strideshop.identity.application.dto.ResetPasswordCommand;

public interface ResetPasswordUseCase {

    /**
     * Đặt mật khẩu mới và đăng xuất mọi phiên của tài khoản. Không đăng nhập: ai cầm link email
     * cũng không có phiên ngay, vẫn phải đăng nhập bằng mật khẩu mới.
     *
     * @throws com.strideshop.identity.domain.exception.ResetTokenInvalidException link không dùng
     *     được nữa
     * @throws com.strideshop.identity.domain.exception.PasswordTooCommonException
     */
    void reset(ResetPasswordCommand command);
}
