package com.strideshop.identity.application.port.driven;

import java.util.Optional;

import com.strideshop.identity.domain.model.PasswordReset;

public interface PasswordResetRepositoryPort {

    /**
     * Ghi link mới của tài khoản, thay link cũ nếu có. Hai request cùng lúc: dòng ghi sau thắng.
     */
    void replace(PasswordReset reset);

    /** Đọc không khóa, để từ chối sớm link hỏng trước khi tốn công băm mật khẩu mới. */
    Optional<PasswordReset> findByTokenHash(String tokenHash);

    /** <b>Khóa dòng</b> tới hết transaction (bên gọi phải đang mở transaction). */
    Optional<PasswordReset> findByTokenHashForUpdate(String tokenHash);

    void save(PasswordReset reset);
}
