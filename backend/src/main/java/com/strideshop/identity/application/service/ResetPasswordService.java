package com.strideshop.identity.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.identity.application.dto.ResetPasswordCommand;
import com.strideshop.identity.application.port.driven.CommonPasswordsPort;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.application.port.driven.PasswordResetRepositoryPort;
import com.strideshop.identity.application.port.driving.ResetPasswordUseCase;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.exception.ResetTokenInvalidException;

import lombok.RequiredArgsConstructor;

/**
 * Đặt mật khẩu mới bằng link trong email (AUTH-03, FR-ACC-04). <b>Phần cốt lõi.</b>
 *
 * <p><b>Cố ý không có {@code @Transactional}</b>, cùng lý do với {@link RegisterAccountService}:
 * băm mật khẩu mất hàng trăm ms, không giữ kết nối DB trong lúc đó.
 *
 * <ol>
 *   <li>Xem link còn dùng được không, đọc không khóa. Chỉ để khỏi băm vô ích, <b>không</b> phải chỗ
 *       chặn dùng hai lần: hai request cùng lúc đều thấy "còn dùng được".
 *   <li>Chặn mật khẩu phổ biến.
 *   <li>Băm mật khẩu mới, không giữ kết nối DB nào.
 *   <li>{@link PasswordResetLifecycle#complete}: một transaction ngắn, khóa dòng link rồi mới dùng.
 *       Đây mới là chỗ quyết định ai thắng.
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class ResetPasswordService implements ResetPasswordUseCase {

    private final PasswordResetRepositoryPort resets;
    private final CommonPasswordsPort commonPasswords;
    private final PasswordHasherPort passwordHasher;
    private final PasswordResetLifecycle lifecycle;
    private final Clock clock;

    @Override
    public void reset(ResetPasswordCommand command) {
        String tokenHash = SecretTokens.hash(command.token());
        Instant now = Instant.now(clock);
        boolean usable = resets.findByTokenHash(tokenHash).filter(r -> r.isUsable(now)).isPresent();
        if (!usable) {
            throw new ResetTokenInvalidException();
        }
        if (commonPasswords.contains(command.newPassword())) {
            throw new PasswordTooCommonException();
        }
        lifecycle.complete(tokenHash, passwordHasher.hash(command.newPassword()));
    }
}
