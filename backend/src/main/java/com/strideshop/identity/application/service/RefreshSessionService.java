package com.strideshop.identity.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.dto.SignedInView;
import com.strideshop.identity.application.port.driven.AccessTokenPort;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driving.RefreshSessionUseCase;
import com.strideshop.identity.domain.exception.RefreshRacedException;
import com.strideshop.identity.domain.exception.SessionEndedException;
import com.strideshop.identity.domain.model.Account;
import com.strideshop.identity.domain.model.TokenUse;

import lombok.RequiredArgsConstructor;

/**
 * Đổi token (FR-ACC-02). Không có {@code @Transactional}, có chủ đích: {@link
 * SessionLifecycle#exchange} phải commit xong (kể cả khi vừa hủy phiên) rồi ở đây mới ném lỗi.
 *
 * <p>Tài khoản đọc lại từ DB mỗi lần đổi, nên đổi vai trò có hiệu lực sau tối đa 15 phút.
 */
@Service
@RequiredArgsConstructor
public class RefreshSessionService implements RefreshSessionUseCase {

    private final SessionLifecycle sessions;
    private final AccountRepositoryPort accounts;
    private final AccessTokenPort accessTokens;

    @Override
    public SignedInView refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new SessionEndedException();
        }
        SessionLifecycle.Exchange exchange = sessions.exchange(refreshToken);
        if (exchange.use() == TokenUse.RACED) {
            throw new RefreshRacedException();
        }
        if (exchange.use() != TokenUse.ACCEPTED) {
            throw new SessionEndedException();
        }
        Account account =
                accounts.findById(exchange.accountId()).orElseThrow(SessionEndedException::new);
        return new SignedInView(
                accessTokens.issue(account), exchange.nextToken(), AccountView.from(account));
    }
}
