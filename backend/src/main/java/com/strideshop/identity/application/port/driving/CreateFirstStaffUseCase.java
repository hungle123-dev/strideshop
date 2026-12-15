package com.strideshop.identity.application.port.driving;

import com.strideshop.identity.application.dto.CreateFirstStaffCommand;

public interface CreateFirstStaffUseCase {

    /**
     * Tạo tài khoản nhân viên, vai trò {@code STAFF} hoặc {@code ADMIN}, nếu email chưa có tài
     * khoản (M4 plan D-14, M5 plan D-8). Đã có thì để nguyên, kể cả khi vai trò khác: không tự nâng
     * hay hạ quyền ai.
     */
    void createIfMissing(CreateFirstStaffCommand command);
}
