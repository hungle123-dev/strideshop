package com.strideshop.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.identity.domain.exception.ResetTokenInvalidException;

class PasswordResetTest {

    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-15T08:00:00Z");

    private final PasswordReset reset = PasswordReset.issue(ACCOUNT, "hash", NOW);

    @Test
    void issued_worksForThirtyMinutes() {
        assertThat(reset.getAccountId()).isEqualTo(ACCOUNT);
        assertThat(reset.getTokenHash()).isEqualTo("hash");
        assertThat(reset.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
        assertThat(reset.getUsedAt()).isNull();
        assertThat(reset.isUsable(NOW)).isTrue();
        assertThat(reset.isUsable(NOW.plus(Duration.ofMinutes(30)).minusMillis(1))).isTrue();
    }

    @Test
    void atTheThirtiethMinute_itHasExpired() {
        Instant expiry = NOW.plus(PasswordReset.LIFETIME);

        assertThat(reset.isUsable(expiry)).isFalse();
        assertThatThrownBy(() -> reset.redeem(expiry))
                .isInstanceOf(ResetTokenInvalidException.class);
        assertThat(reset.getUsedAt()).isNull();
    }

    @Test
    void redeemed_once_thenNeverAgain() {
        Instant later = NOW.plusSeconds(60);
        reset.redeem(later);

        assertThat(reset.getUsedAt()).isEqualTo(later);
        assertThat(reset.isUsable(later)).isFalse();
        assertThatThrownBy(() -> reset.redeem(later.plusSeconds(1)))
                .isInstanceOf(ResetTokenInvalidException.class)
                .hasFieldOrPropertyWithValue("code", "RESET_TOKEN_INVALID");
        assertThat(reset.getUsedAt()).isEqualTo(later);
    }

    @Test
    void accountAndHash_areRequired() {
        assertThatThrownBy(() -> PasswordReset.issue(null, "hash", NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PasswordReset.issue(ACCOUNT, " ", NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
