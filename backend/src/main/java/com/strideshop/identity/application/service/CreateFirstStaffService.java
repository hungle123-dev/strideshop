package com.strideshop.identity.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.strideshop.identity.application.dto.CreateFirstStaffCommand;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.CommonPasswordsPort;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.application.port.driving.CreateFirstStaffUseCase;
import com.strideshop.identity.domain.exception.EmailTakenException;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.model.Account;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateFirstStaffService implements CreateFirstStaffUseCase {

    private final AccountRepositoryPort accounts;
    private final CommonPasswordsPort commonPasswords;
    private final PasswordHasherPort passwordHasher;

    @Override
    public void createIfMissing(CreateFirstStaffCommand command) {
        Optional<Account> existing = accounts.findByEmail(command.email());
        if (existing.isPresent()) {
            warnIfRoleDiffers(existing.get(), command);
            return;
        }
        if (commonPasswords.contains(command.password())) {
            throw new PasswordTooCommonException();
        }
        try {
            Account staff =
                    accounts.save(
                            Account.staff(
                                    command.email(),
                                    passwordHasher.hash(command.password()),
                                    command.role()));
            log.info("account.first-staff.created id={} role={}", staff.getId(), staff.getRole());
        } catch (EmailTakenException e) {
            // một instance khác khởi động cùng lúc vừa tạo xong
            log.info("account.first-staff.exists");
        }
    }

    /**
     * Không tự đổi quyền: ai đó có thể đã đăng ký trước bằng email này, hoặc cấu hình vừa bị sửa.
     * Chỉ báo để người vận hành biết vì sao không có tài khoản như mong đợi.
     */
    private static void warnIfRoleDiffers(Account account, CreateFirstStaffCommand command) {
        if (account.getRole() != command.role()) {
            log.warn(
                    "account.first-staff.not-created id={}: an account with role {} already has"
                            + " this email",
                    account.getId(),
                    account.getRole());
        }
    }
}
