package com.strideshop.identity.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.PasswordResetMailPort;
import com.strideshop.identity.application.port.driven.PasswordResetRepositoryPort;
import com.strideshop.identity.application.port.driving.ForgotPasswordUseCase;
import com.strideshop.identity.domain.model.Account;
import com.strideshop.identity.domain.model.PasswordReset;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Khách bấm "Quên mật khẩu" (AUTH-03, FR-ACC-04, M4 plan D-12).
 *
 * <p><b>Cố ý không có {@code @Transactional}.</b> {@link PasswordResetRepositoryPort#replace} tự
 * commit, rồi mới gửi email: link tới tay khách thì DB đã biết nó. Gửi email trên thread khác
 * ({@link PasswordResetMailPort}), nên email có tài khoản hay không thì response cũng về gần như
 * cùng lúc.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ForgotPasswordService implements ForgotPasswordUseCase {

    private final AccountRepositoryPort accounts;
    private final PasswordResetRepositoryPort resets;
    private final PasswordResetMailPort mail;
    private final Clock clock;

    @Override
    public void requestReset(Email email) {
        Optional<Account> found = accounts.findByEmail(email);
        if (found.isEmpty()) {
            log.info("password.reset-requested knownAccount=false");
            return;
        }
        Account account = found.get();
        String token = SecretTokens.newToken();
        resets.replace(
                PasswordReset.issue(account.getId(), SecretTokens.hash(token), Instant.now(clock)));
        log.info("password.reset-requested account={}", account.getId());
        mail.sendResetLink(account.getEmail(), token);
    }
}
