package com.strideshop.identity.application.port.driven;

import com.strideshop.identity.domain.model.RawPassword;

/** Băm mật khẩu. Cố ý chậm (hàng trăm ms CPU), nên đừng gọi khi đang mở transaction. */
public interface PasswordHasherPort {

    String hash(RawPassword password);
}
