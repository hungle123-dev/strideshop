package com.strideshop.identity.application.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.strideshop.identity.application.dto.RegisterAccountCommand;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.CommonPasswordsPort;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.application.port.driving.CreateFirstStaffUseCase;
import com.strideshop.identity.domain.exception.EmailTakenException;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.model.Account;
import com.strideshop.identity.domain.model.Role;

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
    public void createIfMissing(RegisterAccountCommand command) {
        Optional<Account> existing = accounts.findByEmail(command.email());
        if (existing.isPresent()) {
            warnIfCustomer(existing.get());
            return;
        }
        if (commonPasswords.contains(command.password())) {
            throw new PasswordTooCommonException();
        }
        try {
            Account staff =
                    accounts.save(
                            Account.staff(
                                    command.email(), passwordHasher.hash(command.password())));
            log.info("account.first-staff.created id={}", staff.getId());
        } catch (EmailTakenException e) {
            // một instance khác khởi động cùng lúc vừa tạo xong
            log.info("account.first-staff.exists");
        }
    }

    /** Không tự nâng quyền: ai đó có thể đã đăng ký trước bằng email này. */
    private static void warnIfCustomer(Account account) {
        if (account.getRole() == Role.CUSTOMER) {
            log.warn(
                    "account.first-staff.not-created id={}: a customer account already has this"
                            + " email",
                    account.getId());
        }
    }
}
