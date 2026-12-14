package com.strideshop.identity.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** AUTH-02, M4 plan D-4: the whole rotation rule, told as An's day. */
class SessionTest {

    private static final Instant EIGHT = Instant.parse("2026-12-14T08:00:00Z");
    private static final Instant TWENTY_PAST = EIGHT.plus(Duration.ofMinutes(20));
    private static final UUID AN = UUID.randomUUID();

    private final Session session = Session.open(AN, EIGHT);
    private final RefreshToken r1 = session.issueToken("r1");

    @Test
    void signingIn_opensASessionForSevenDays_withAnUnusedToken() {
        assertThat(session.getAccountId()).isEqualTo(AN);
        assertThat(session.getExpiresAt()).isEqualTo(EIGHT.plus(Duration.ofDays(7)));
        assertThat(session.isActive(EIGHT)).isTrue();
        assertThat(r1.getHash()).isEqualTo("r1");
        assertThat(r1.getSessionId()).isEqualTo(session.getId());
        assertThat(r1.getUsedAt()).isNull();
    }

    @Test
    void firstUse_isAccepted_andTheSevenDaysStartAgain() {
        assertThat(session.use(r1, TWENTY_PAST)).isEqualTo(TokenUse.ACCEPTED);

        assertThat(r1.getUsedAt()).isEqualTo(TWENTY_PAST);
        assertThat(session.getExpiresAt()).isEqualTo(TWENTY_PAST.plus(Duration.ofDays(7)));
    }

    @Test
    void secondTab_withinTenSeconds_mayTryAgain_andNothingChanges() {
        session.use(r1, TWENTY_PAST);

        assertThat(session.use(r1, TWENTY_PAST.plusMillis(10))).isEqualTo(TokenUse.RACED);
        assertThat(session.use(r1, TWENTY_PAST.plusMillis(9_999))).isEqualTo(TokenUse.RACED);

        assertThat(session.isActive(TWENTY_PAST)).isTrue();
        assertThat(r1.getUsedAt()).isEqualTo(TWENTY_PAST); // the window does not slide
        assertThat(session.getExpiresAt()).isEqualTo(TWENTY_PAST.plus(Duration.ofDays(7)));
    }

    @Test
    void usedTokenComingBackAfterTenSeconds_endsTheWholeSession() {
        session.use(r1, TWENTY_PAST);
        RefreshToken r2 = session.issueToken("r2");
        Instant later = TWENTY_PAST.plusSeconds(10);

        assertThat(session.use(r1, later)).isEqualTo(TokenUse.REUSED);

        assertThat(session.getRevokedAt()).isEqualTo(later);
        // the newest token dies with it: nobody knows which of the two holders is An
        assertThat(session.use(r2, later)).isEqualTo(TokenUse.SESSION_ENDED);
        assertThat(r2.getUsedAt()).isNull();
    }

    @Test
    void sevenDaysWithoutAVisit_endsTheSession() {
        Instant expiry = EIGHT.plus(Duration.ofDays(7));

        assertThat(session.isActive(expiry.minusMillis(1))).isTrue();
        assertThat(session.use(r1, expiry)).isEqualTo(TokenUse.SESSION_ENDED);
        assertThat(r1.getUsedAt()).isNull();
    }

    @Test
    void signingOut_endsTheSession_andKeepsTheFirstMoment() {
        session.revoke(EIGHT.plusSeconds(1));
        session.revoke(EIGHT.plusSeconds(9));

        assertThat(session.getRevokedAt()).isEqualTo(EIGHT.plusSeconds(1));
        assertThat(session.use(r1, EIGHT.plusSeconds(2))).isEqualTo(TokenUse.SESSION_ENDED);
    }

    @Test
    void misuse_isAProgrammingError() {
        RefreshToken foreign = Session.open(AN, EIGHT).issueToken("x");

        assertThatThrownBy(() -> session.use(foreign, EIGHT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Session.open(null, EIGHT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> session.issueToken(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
