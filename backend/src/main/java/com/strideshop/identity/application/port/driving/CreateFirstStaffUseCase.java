package com.strideshop.identity.application.port.driving;

import com.strideshop.identity.application.dto.RegisterAccountCommand;

public interface CreateFirstStaffUseCase {

    /**
     * Tạo tài khoản nhân viên nếu email chưa có tài khoản (M4 plan D-14). Đã có thì để nguyên, kể
     * cả khi đó là tài khoản khách: không tự nâng quyền ai.
     */
    void createIfMissing(RegisterAccountCommand command);
}
