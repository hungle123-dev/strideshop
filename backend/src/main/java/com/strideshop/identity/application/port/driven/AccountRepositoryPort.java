package com.strideshop.identity.application.port.driven;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.domain.model.Account;

public interface AccountRepositoryPort {

    /**
     * @throws com.strideshop.identity.domain.exception.EmailTakenException email đã có tài khoản
     *     khác, kể cả khi hai request đăng ký cùng lúc
     */
    Account save(Account account);

    boolean existsByEmail(Email email);
}
