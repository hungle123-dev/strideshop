package com.strideshop.identity.application.port.driving;

import com.strideshop.identity.application.dto.LoginCommand;
import com.strideshop.identity.application.dto.SignedInView;

public interface LoginUseCase {

    /**
     * @throws com.strideshop.identity.domain.exception.InvalidCredentialsException email không có
     *     tài khoản hoặc sai mật khẩu
     */
    SignedInView login(LoginCommand command);
}
