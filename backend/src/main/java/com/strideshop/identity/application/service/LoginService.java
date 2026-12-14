package com.strideshop.identity.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.dto.LoginCommand;
import com.strideshop.identity.application.dto.SignedInView;
import com.strideshop.identity.application.port.driven.AccessTokenPort;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.application.port.driving.LoginUseCase;
import com.strideshop.identity.domain.exception.InvalidCredentialsException;
import com.strideshop.identity.domain.model.Account;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Đăng nhập (FR-ACC-02). Không có {@code @Transactional}: kiểm mật khẩu mất hàng trăm ms, không giữ
 * kết nối DB trong lúc đó (như {@link RegisterAccountService}).
 *
 * <p>Email không có tài khoản vẫn chạy một lần kiểm mật khẩu. Bỏ qua bước đó thì trả lời nhanh hơn
 * hẳn, và chỉ cần bấm giờ là dò được email nào có tài khoản.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginService implements LoginUseCase {

    private final AccountRepositoryPort accounts;
    private final PasswordHasherPort passwordHasher;
    private final SessionLifecycle sessions;
    private final AccessTokenPort accessTokens;

    @Override
    public SignedInView login(LoginCommand command) {
        Account account = accounts.findByEmail(command.email()).orElse(null);
        String hash = account == null ? null : account.getPasswordHash();
        if (!passwordHasher.matches(command.password(), hash)) {
            log.info("login.failed knownAccount={}", account != null);
            throw new InvalidCredentialsException();
        }
        String refreshToken = sessions.open(account.getId());
        return new SignedInView(
                accessTokens.issue(account), refreshToken, AccountView.from(account));
    }
}
