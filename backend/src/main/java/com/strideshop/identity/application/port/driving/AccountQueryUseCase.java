package com.strideshop.identity.application.port.driving;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.identity.application.dto.AccountView;

public interface AccountQueryUseCase {

    /**
     * @throws com.strideshop.identity.domain.exception.LoginRequiredException tài khoản không còn
     */
    AccountView get(UUID accountId);

    /** Cho module khác cần biết tài khoản nào đã làm gì; rỗng khi không có tài khoản này. */
    Optional<AccountView> find(UUID accountId);
}
