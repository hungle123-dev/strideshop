package com.strideshop.identity.application.port.driving;

import com.strideshop.identity.application.dto.SignedInView;

public interface RefreshSessionUseCase {

    /**
     * Đổi refresh token lấy một cặp token mới.
     *
     * @param refreshToken từ cookie; {@code null} khi không có
     * @throws com.strideshop.identity.domain.exception.SessionEndedException phải đăng nhập lại
     * @throws com.strideshop.identity.domain.exception.RefreshRacedException tab khác vừa đổi, thử
     *     lại
     */
    SignedInView refresh(String refreshToken);
}
