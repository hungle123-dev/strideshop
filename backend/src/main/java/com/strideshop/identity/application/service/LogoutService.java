package com.strideshop.identity.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.identity.application.port.driving.LogoutUseCase;

import lombok.RequiredArgsConstructor;

/** Access token đang có vẫn dùng được tới khi hết hạn, tối đa 15 phút (ADR-0003). */
@Service
@RequiredArgsConstructor
public class LogoutService implements LogoutUseCase {

    private final SessionLifecycle sessions;

    @Override
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            sessions.end(refreshToken);
        }
    }
}
