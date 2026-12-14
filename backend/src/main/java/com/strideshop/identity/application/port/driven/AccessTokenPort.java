package com.strideshop.identity.application.port.driven;

import com.strideshop.identity.application.dto.AccessTokenView;
import com.strideshop.identity.domain.model.Account;

public interface AccessTokenPort {

    /** Access token mới cho tài khoản, đã ký. Không lưu ở đâu cả: chữ ký là bằng chứng. */
    AccessTokenView issue(Account account);
}
