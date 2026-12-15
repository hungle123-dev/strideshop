package com.strideshop.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentMatchers;

import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.application.dto.AccessTokenView;
import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.dto.CreateFirstStaffCommand;
import com.strideshop.identity.application.dto.LoginCommand;
import com.strideshop.identity.application.dto.SignedInView;
import com.strideshop.identity.application.port.driven.AccessTokenPort;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.CommonPasswordsPort;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.application.service.SessionLifecycle.Exchange;
import com.strideshop.identity.domain.exception.EmailTakenException;
import com.strideshop.identity.domain.exception.InvalidCredentialsException;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.exception.RefreshRacedException;
import com.strideshop.identity.domain.exception.SessionEndedException;
import com.strideshop.identity.domain.model.Account;
import com.strideshop.identity.domain.model.RawPassword;
import com.strideshop.identity.domain.model.Role;
import com.strideshop.identity.domain.model.TokenUse;

/** AUTH-02 use cases without a database; what they do to the rows is in SignInIT. */
class SignInServicesTest {

    private static final Email EMAIL = new Email("an@example.com");
    private static final RawPassword PASSWORD = new RawPassword("giay chay bo");
    private static final LoginCommand LOGIN = new LoginCommand(EMAIL, PASSWORD);

    private final AccountRepositoryPort accounts = mock(AccountRepositoryPort.class);
    private final PasswordHasherPort hasher = mock(PasswordHasherPort.class);
    private final CommonPasswordsPort commonPasswords = mock(CommonPasswordsPort.class);
    private final AccessTokenPort accessTokens = mock(AccessTokenPort.class);
    private final SessionLifecycle sessions = mock(SessionLifecycle.class);

    private final Account an = Account.registerCustomer(EMAIL, "{bcrypt}hash");

    private final LoginService login = new LoginService(accounts, hasher, sessions, accessTokens);
    private final RefreshSessionService refresh =
            new RefreshSessionService(sessions, accounts, accessTokens);

    @BeforeEach
    void anHasAnAccount() {
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(an));
        when(accounts.findById(an.getId())).thenReturn(Optional.of(an));
        when(accessTokens.issue(an)).thenReturn(new AccessTokenView("jwt", Duration.ofMinutes(15)));
    }

    @Test
    void rightPassword_opensASession_andReturnsBothTokens() {
        when(hasher.matches(PASSWORD, "{bcrypt}hash")).thenReturn(true);
        when(sessions.open(an.getId())).thenReturn("r1");

        SignedInView view = login.login(LOGIN);

        assertThat(view.accessToken().value()).isEqualTo("jwt");
        assertThat(view.refreshToken()).isEqualTo("r1");
        assertThat(view.account().email()).isEqualTo("an@example.com");
    }

    @Test
    void wrongPassword_andUnknownEmail_failTheSameWay_bothPayingForOneCheck() {
        when(hasher.matches(PASSWORD, "{bcrypt}hash")).thenReturn(false);
        assertThatThrownBy(() -> login.login(LOGIN))
                .isInstanceOf(InvalidCredentialsException.class);

        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> login.login(LOGIN))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(hasher).matches(PASSWORD, null); // the time it takes must not tell them apart
        verifyNoInteractions(sessions, accessTokens);
    }

    @Test
    void acceptedExchange_returnsANewPair_withTheAccountReadAgain() {
        when(sessions.exchange("r1")).thenReturn(new Exchange(TokenUse.ACCEPTED, an.getId(), "r2"));

        SignedInView view = refresh.refresh("r1");

        assertThat(view.refreshToken()).isEqualTo("r2");
        assertThat(view.accessToken().value()).isEqualTo("jwt");
        verify(accounts).findById(an.getId());
    }

    @Test
    void racedExchange_asksToTryAgain() {
        when(sessions.exchange("r1")).thenReturn(new Exchange(TokenUse.RACED, null, null));

        assertThatThrownBy(() -> refresh.refresh("r1")).isInstanceOf(RefreshRacedException.class);
    }

    @ParameterizedTest
    @EnumSource(names = {"REUSED", "SESSION_ENDED"})
    void refusedExchange_saysTheSame_whateverTheReason(TokenUse use) {
        when(sessions.exchange("r1")).thenReturn(new Exchange(use, null, null));

        assertThatThrownBy(() -> refresh.refresh("r1")).isInstanceOf(SessionEndedException.class);
    }

    @Test
    void noToken_orAccountGone_isAnEndedSession() {
        assertThatThrownBy(() -> refresh.refresh(null)).isInstanceOf(SessionEndedException.class);
        assertThatThrownBy(() -> refresh.refresh(" ")).isInstanceOf(SessionEndedException.class);
        verifyNoInteractions(sessions);

        when(sessions.exchange("r1"))
                .thenReturn(new Exchange(TokenUse.ACCEPTED, UUID.randomUUID(), "r2"));
        assertThatThrownBy(() -> refresh.refresh("r1")).isInstanceOf(SessionEndedException.class);
    }

    @Test
    void logoutWithoutAToken_doesNothing() {
        LogoutService logout = new LogoutService(sessions);

        logout.logout(null);
        logout.logout(" ");
        verifyNoInteractions(sessions);

        logout.logout("r1");
        verify(sessions).end("r1");
    }

    @Test
    void firstStaff_isCreatedOnce_andNeverPromotesAnybody() {
        CreateFirstStaffService service =
                new CreateFirstStaffService(accounts, commonPasswords, hasher);
        CreateFirstStaffCommand command = new CreateFirstStaffCommand(EMAIL, PASSWORD, Role.STAFF);

        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(an)); // a customer
        service.createIfMissing(command);
        verify(accounts, never()).save(any());

        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(hasher.hash(PASSWORD)).thenReturn("{bcrypt}hash");
        when(accounts.save(any())).thenAnswer(call -> call.getArgument(0));
        service.createIfMissing(command);
        verify(accounts)
                .save(
                        ArgumentMatchers.<Account>argThat(
                                account -> account.getRole() == Role.STAFF));

        // another instance starting at the same moment won
        when(accounts.save(any())).thenThrow(new EmailTakenException());
        service.createIfMissing(command);

        when(commonPasswords.contains(PASSWORD)).thenReturn(true);
        assertThatThrownBy(() -> service.createIfMissing(command))
                .isInstanceOf(PasswordTooCommonException.class);
    }

    @Test
    void firstAdmin_getsTheConfiguredRole_butAnExistingStaffIsNotPromoted() {
        CreateFirstStaffService service =
                new CreateFirstStaffService(accounts, commonPasswords, hasher);
        CreateFirstStaffCommand command = new CreateFirstStaffCommand(EMAIL, PASSWORD, Role.ADMIN);

        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(hasher.hash(PASSWORD)).thenReturn("{bcrypt}hash");
        when(accounts.save(any())).thenAnswer(call -> call.getArgument(0));
        service.createIfMissing(command);
        verify(accounts)
                .save(
                        ArgumentMatchers.<Account>argThat(
                                account -> account.getRole() == Role.ADMIN));

        Account staff = Account.staff(EMAIL, "{bcrypt}hash", Role.STAFF);
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(staff));
        service.createIfMissing(command);
        verify(accounts).save(any()); // still only the first one
        assertThat(staff.getRole()).isEqualTo(Role.STAFF);
    }

    @Test
    void nothingThatCarriesATokenPrintsIt() {
        SignedInView view =
                new SignedInView(
                        new AccessTokenView("secret-jwt", Duration.ofMinutes(15)),
                        "secret-refresh",
                        AccountView.from(an));

        assertThat(
                        view
                                + " "
                                + view.accessToken()
                                + new Exchange(TokenUse.ACCEPTED, null, "secret-r"))
                .doesNotContain("secret")
                .doesNotContain("an@example.com");
    }
}
