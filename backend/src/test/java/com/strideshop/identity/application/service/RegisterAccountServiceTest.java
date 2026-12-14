package com.strideshop.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.dto.RegisterAccountCommand;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.CommonPasswordsPort;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.domain.exception.EmailTakenException;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.model.Account;
import com.strideshop.identity.domain.model.RawPassword;

/** AUTH-01 (FR-ACC-01): the order of the steps, without a database and without real hashing. */
class RegisterAccountServiceTest {

    private static final Email EMAIL = new Email("an@example.com");
    private static final RawPassword PASSWORD = new RawPassword("giay chay bo");

    private final AccountRepositoryPort accounts = mock(AccountRepositoryPort.class);
    private final CommonPasswordsPort commonPasswords = mock(CommonPasswordsPort.class);
    private final PasswordHasherPort hasher = mock(PasswordHasherPort.class);
    private final RegisterAccountService service =
            new RegisterAccountService(accounts, commonPasswords, hasher);

    @Test
    void newEmail_savesACustomerWithTheHash() {
        when(hasher.hash(PASSWORD)).thenReturn("{bcrypt}hash");
        when(accounts.save(any())).thenAnswer(call -> call.getArgument(0));

        AccountView view = service.execute(new RegisterAccountCommand(EMAIL, PASSWORD));

        assertThat(view.id()).isNotNull();
        assertThat(view.email()).isEqualTo("an@example.com");
        assertThat(view.role()).isEqualTo("CUSTOMER");
        verify(accounts)
                .save(
                        ArgumentMatchers.<Account>argThat(
                                account -> account.getPasswordHash().equals("{bcrypt}hash")));
    }

    @Test
    void commonPassword_isRefused_beforeAnythingElse() {
        when(commonPasswords.contains(PASSWORD)).thenReturn(true);

        assertThatThrownBy(() -> service.execute(new RegisterAccountCommand(EMAIL, PASSWORD)))
                .isInstanceOf(PasswordTooCommonException.class);
        verify(hasher, never()).hash(any());
        verify(accounts, never()).save(any());
    }

    @Test
    void takenEmail_isRefused_withoutPayingForAHash() {
        when(accounts.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> service.execute(new RegisterAccountCommand(EMAIL, PASSWORD)))
                .isInstanceOf(EmailTakenException.class)
                .hasMessageNotContaining("an@example.com");
        verify(hasher, never()).hash(any());
    }

    /**
     * REV-03: hashing takes hundreds of milliseconds. Inside a transaction it would hold a pooled
     * connection for nothing, and a few dozen sign-ups would starve every other request.
     */
    @Test
    void hashingNeverRunsInsideATransaction() {
        assertThat(AnnotatedElementUtils.hasAnnotation(service.getClass(), Transactional.class))
                .isFalse();
        assertThat(Arrays.stream(service.getClass().getDeclaredMethods()))
                .noneMatch(m -> AnnotatedElementUtils.hasAnnotation(m, Transactional.class));
    }
}
