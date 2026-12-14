package com.strideshop.identity.application.port.driven;

import com.strideshop.identity.domain.model.RawPassword;

/** Băm và kiểm mật khẩu. Cố ý chậm (hàng trăm ms CPU), nên đừng gọi khi đang mở transaction. */
public interface PasswordHasherPort {

    String hash(RawPassword password);

    /**
     * @param hash bản băm đã lưu; {@code null} khi không có tài khoản: vẫn tốn thời gian như kiểm
     *     thật rồi trả {@code false}, để thời gian trả lời không lộ email nào có tài khoản
     */
    boolean matches(RawPassword password, String hash);
}
