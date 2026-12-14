package com.strideshop.identity.application.port.driving;

import java.util.UUID;

import com.strideshop.identity.application.dto.AccountView;

public interface AccountQueryUseCase {

    /**
     * @throws com.strideshop.identity.domain.exception.LoginRequiredException tài khoản không còn
     */
    AccountView get(UUID accountId);
}
