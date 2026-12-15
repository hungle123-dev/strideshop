package com.strideshop.identity.application.port.driving;

import com.strideshop.common.domain.model.Email;

public interface ForgotPasswordUseCase {

    /**
     * Gửi link đặt lại mật khẩu nếu email có tài khoản. Không cho bên gọi biết có hay không: trả về
     * như nhau, email gửi sau, trên thread khác.
     */
    void requestReset(Email email);
}
