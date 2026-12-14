package com.strideshop.identity.application.port.driving;

public interface LogoutUseCase {

    /** Kết thúc phiên của token này. Token lạ hoặc {@code null} thì không làm gì, không báo lỗi. */
    void logout(String refreshToken);
}
