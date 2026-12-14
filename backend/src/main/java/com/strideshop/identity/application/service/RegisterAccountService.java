package com.strideshop.identity.application.service;

import org.springframework.stereotype.Service;

import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.dto.RegisterAccountCommand;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.CommonPasswordsPort;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.application.port.driving.RegisterAccountUseCase;
import com.strideshop.identity.domain.exception.EmailTakenException;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.model.Account;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Khách đăng ký tài khoản (AUTH-01, FR-ACC-01).
 *
 * <p><b>Cố ý không có {@code @Transactional}.</b> Băm mật khẩu mất hàng trăm ms CPU; làm trong
 * transaction là giữ một kết nối DB suốt thời gian đó, vài chục người đăng ký cùng lúc là cạn pool
 * (bài học REV-03). Mỗi lời gọi repository tự mở transaction ngắn của nó.
 *
 * <ol>
 *   <li>Chặn mật khẩu phổ biến: rẻ nhất, làm trước.
 *   <li>Xem email đã có chưa, chỉ để khỏi băm vô ích. Đây <b>không phải</b> chỗ chống trùng: hai
 *       request cùng lúc đều thấy "chưa có".
 *   <li>Băm, không giữ kết nối DB nào.
 *   <li>Lưu. {@code uk_account_email} quyết định ai thắng, người thua nhận {@link
 *       EmailTakenException}.
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegisterAccountService implements RegisterAccountUseCase {

    private final AccountRepositoryPort accounts;
    private final CommonPasswordsPort commonPasswords;
    private final PasswordHasherPort passwordHasher;

    @Override
    public AccountView execute(RegisterAccountCommand command) {
        if (commonPasswords.contains(command.password())) {
            throw new PasswordTooCommonException();
        }
        if (accounts.existsByEmail(command.email())) {
            throw new EmailTakenException();
        }
        String hash = passwordHasher.hash(command.password());
        Account saved = accounts.save(Account.registerCustomer(command.email(), hash));
        log.info("account.registered id={}", saved.getId());
        return new AccountView(saved.getId(), saved.getEmail().value(), saved.getRole().name());
    }
}
