package com.strideshop.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.identity.application.dto.ResetPasswordCommand;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driven.CommonPasswordsPort;
import com.strideshop.identity.application.port.driven.PasswordHasherPort;
import com.strideshop.identity.application.port.driven.PasswordResetMailPort;
import com.strideshop.identity.application.port.driven.PasswordResetRepositoryPort;
import com.strideshop.identity.application.port.driven.SessionRepositoryPort;
import com.strideshop.identity.domain.exception.PasswordTooCommonException;
import com.strideshop.identity.domain.exception.ResetTokenInvalidException;
import com.strideshop.identity.domain.model.Account;
import com.strideshop.identity.domain.model.PasswordReset;
import com.strideshop.identity.domain.model.RawPassword;

/** AUTH-03 use cases without a database; what they do to the rows is in PasswordResetIT. */
class PasswordResetServicesTest {

    private static final Email EMAIL = new Email("an@example.com");
    private static final Instant NOW = Instant.parse("2026-12-15T08:00:00Z");
    private static final String TOKEN = "token-from-the-email";
    private static final String HASH = SecretTokens.hash(TOKEN);
    private static final RawPassword NEW_PASSWORD = new RawPassword("giay chay bo moi");
    private static final ResetPasswordCommand COMMAND =
            new ResetPasswordCommand(TOKEN, NEW_PASSWORD);

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final AccountRepositoryPort accounts = mock(AccountRepositoryPort.class);
    private final PasswordResetRepositoryPort resets = mock(PasswordResetRepositoryPort.class);
    private final PasswordResetMailPort mail = mock(PasswordResetMailPort.class);
    private final CommonPasswordsPort commonPasswords = mock(CommonPasswordsPort.class);
    private final PasswordHasherPort hasher = mock(PasswordHasherPort.class);
    private final SessionRepositoryPort sessions = mock(SessionRepositoryPort.class);
    private final PasswordResetLifecycle lifecycle = mock(PasswordResetLifecycle.class);

    private final Account an = Account.registerCustomer(EMAIL, "{bcrypt}old");

    private final ForgotPasswordService forgot =
            new ForgotPasswordService(accounts, resets, mail, clock);
    private final ResetPasswordService reset =
            new ResetPasswordService(resets, commonPasswords, hasher, lifecycle, clock);
    private final PasswordResetLifecycle realLifecycle =
            new PasswordResetLifecycle(resets, accounts, sessions, clock);

    // --- forgot ---

    @Test
    void forgot_knownEmail_storesOnlyTheHash_andMailsTheTokenItself() {
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(an));

        forgot.requestReset(EMAIL);

        ArgumentCaptor<PasswordReset> stored = ArgumentCaptor.forClass(PasswordReset.class);
        ArgumentCaptor<String> mailed = ArgumentCaptor.forClass(String.class);
        InOrder order = inOrder(resets, mail);
        order.verify(resets).replace(stored.capture());
        order.verify(mail).sendResetLink(org.mockito.ArgumentMatchers.eq(EMAIL), mailed.capture());
        assertThat(stored.getValue().getAccountId()).isEqualTo(an.getId());
        assertThat(stored.getValue().getTokenHash())
                .isEqualTo(SecretTokens.hash(mailed.getValue()))
                .isNotEqualTo(mailed.getValue());
        assertThat(stored.getValue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void forgot_unknownEmail_writesNothing_sendsNothing() {
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());

        forgot.requestReset(EMAIL);

        verifyNoInteractions(resets, mail);
    }

    // --- reset ---

    @Test
    void reset_usableLink_hashesFirst_thenCompletesWithTheHashOfTheToken() {
        when(resets.findByTokenHash(HASH)).thenReturn(Optional.of(issued(NOW)));
        when(hasher.hash(NEW_PASSWORD)).thenReturn("{bcrypt}new");

        reset.reset(COMMAND);

        InOrder order = inOrder(hasher, lifecycle);
        order.verify(hasher).hash(NEW_PASSWORD);
        order.verify(lifecycle).complete(HASH, "{bcrypt}new");
    }

    @Test
    void reset_unknownLink_isRefused_withoutPayingForAHash() {
        when(resets.findByTokenHash(HASH)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reset.reset(COMMAND))
                .isInstanceOf(ResetTokenInvalidException.class);
        verifyNoInteractions(hasher, lifecycle);
    }

    @Test
    void reset_expiredLink_isRefused_withoutPayingForAHash() {
        when(resets.findByTokenHash(HASH))
                .thenReturn(Optional.of(issued(NOW.minus(PasswordReset.LIFETIME))));

        assertThatThrownBy(() -> reset.reset(COMMAND))
                .isInstanceOf(ResetTokenInvalidException.class);
        verifyNoInteractions(hasher, lifecycle);
    }

    @Test
    void reset_commonPassword_isRefused_withoutPayingForAHash() {
        when(resets.findByTokenHash(HASH)).thenReturn(Optional.of(issued(NOW)));
        when(commonPasswords.contains(NEW_PASSWORD)).thenReturn(true);

        assertThatThrownBy(() -> reset.reset(COMMAND))
                .isInstanceOf(PasswordTooCommonException.class);
        verifyNoInteractions(hasher, lifecycle);
    }

    // --- the transaction ---

    @Test
    void complete_marksTheLinkUsed_changesThePassword_andEndsEverySession() {
        PasswordReset link = issued(NOW.minusSeconds(60));
        when(resets.findByTokenHashForUpdate(HASH)).thenReturn(Optional.of(link));
        when(accounts.findById(an.getId())).thenReturn(Optional.of(an));

        realLifecycle.complete(HASH, "{bcrypt}new");

        assertThat(link.getUsedAt()).isEqualTo(NOW);
        assertThat(an.getPasswordHash()).isEqualTo("{bcrypt}new");
        verify(resets).save(link);
        verify(accounts).save(an);
        verify(sessions).revokeAll(an.getId(), NOW);
    }

    /** Used by the other tab while this one was hashing. */
    @Test
    void complete_linkAlreadyUsed_changesNothing() {
        PasswordReset link = issued(NOW.minusSeconds(60));
        link.redeem(NOW.minusSeconds(1));
        when(resets.findByTokenHashForUpdate(HASH)).thenReturn(Optional.of(link));

        assertThatThrownBy(() -> realLifecycle.complete(HASH, "{bcrypt}new"))
                .isInstanceOf(ResetTokenInvalidException.class);
        verify(resets, never()).save(any());
        verify(accounts, never()).save(any());
        verify(sessions, never()).revokeAll(any(), any());
    }

    /** A newer email replaced the link while this one was hashing. */
    @Test
    void complete_linkReplacedMeanwhile_isRefused() {
        when(resets.findByTokenHashForUpdate(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> realLifecycle.complete(HASH, "{bcrypt}new"))
                .isInstanceOf(ResetTokenInvalidException.class);
        verifyNoInteractions(accounts, sessions);
    }

    @Test
    void command_neverPrintsTheToken() {
        assertThat(COMMAND.toString()).doesNotContain(TOKEN).isEqualTo("ResetPasswordCommand[***]");
    }

    private PasswordReset issued(Instant at) {
        return PasswordReset.issue(an.getId(), HASH, at);
    }
}
