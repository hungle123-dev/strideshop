package com.strideshop.identity.infrastructure.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.identity.application.port.driving.PurgeEndedSessionsUseCase;
import com.strideshop.support.IntegrationTest;

/**
 * CART-06 acceptance (TD-20): sessions that ended more than 30 days ago go, with their refresh
 * tokens; a live session keeps every token, used ones included (reuse detection, ADR-0003).
 */
@IntegrationTest
class EndedSessionCleanupIT {

    private static final Instant NOW = Instant.parse("2026-12-16T20:43:00Z");

    @Autowired PurgeEndedSessionsUseCase purge;
    @Autowired EndedSessionCleanupJob job;
    @Autowired JdbcClient jdbc;

    private final UUID account = UUID.randomUUID();

    @BeforeEach
    void anAccount() {
        jdbc.sql(
                        "INSERT INTO identity.account (id, email, password_hash, role, created_at,"
                                + " updated_at) VALUES (?, ?, '{noop}not-a-real-password-hash',"
                                + " 'CUSTOMER', now(), now())")
                .params(account, account + "@example.com")
                .update();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM identity.account WHERE id = ?").param(account).update();
        // job.run() goes through ShedLock and leaves its lock row; other job ITs count those rows
        jdbc.sql("DELETE FROM common.shedlock WHERE name = 'ended-session-cleanup'").update();
    }

    @Test
    void endedLongAgo_isDeletedWithItsTokens_aLiveOrRecentlyEndedSessionStays() {
        UUID signedOutLongAgo = session(daysAgo(10), daysAgo(40)); // revoked 40 days ago
        UUID expiredLongAgo = session(daysAgo(31), null);
        UUID signedOutRecently = session(daysAgo(-5), daysAgo(2));
        UUID live = session(daysAgo(-6), null);
        // a live session whose first sign-in was long ago: its used tokens are evidence, keep them
        token(live, daysAgo(90));

        int deleted = purge.purge(NOW, 500, 200);

        assertThat(deleted).isEqualTo(2);
        assertThat(sessions()).containsExactlyInAnyOrder(signedOutRecently, live);
        assertThat(tokensOf(signedOutLongAgo)).isZero();
        assertThat(tokensOf(expiredLongAgo)).isZero();
        assertThat(tokensOf(live)).isEqualTo(2);
    }

    @Test
    void manyEndedSessions_goInSeveralBatches() {
        for (int i = 0; i < 5; i++) {
            session(daysAgo(60), null);
        }

        assertThat(purge.purge(NOW, 2, 200)).isEqualTo(5);
        assertThat(sessions()).isEmpty();
    }

    @Test
    void theJob_runsTheCleanup() {
        session(Instant.now().minus(Duration.ofDays(31)), null);

        assertThat(job.run()).isEqualTo(1);
    }

    private UUID session(Instant expiresAt, Instant revokedAt) {
        UUID id = UUID.randomUUID();
        Instant created = expiresAt.minus(Duration.ofDays(7));
        jdbc.sql(
                        "INSERT INTO identity.session (id, account_id, expires_at, revoked_at,"
                                + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)")
                .params(
                        id,
                        account,
                        Timestamp.from(expiresAt),
                        revokedAt == null ? null : Timestamp.from(revokedAt),
                        Timestamp.from(created),
                        Timestamp.from(created))
                .update();
        token(id, created);
        return id;
    }

    private void token(UUID session, Instant usedAt) {
        jdbc.sql(
                        "INSERT INTO identity.refresh_token (token_hash, session_id, used_at)"
                                + " VALUES (encode(sha256(gen_random_uuid()::text::bytea), 'hex'),"
                                + " ?, ?)")
                .params(session, Timestamp.from(usedAt))
                .update();
    }

    private static Instant daysAgo(int days) {
        return NOW.minus(Duration.ofDays(days));
    }

    private java.util.List<UUID> sessions() {
        return jdbc.sql("SELECT id FROM identity.session WHERE account_id = ?")
                .param(account)
                .query(UUID.class)
                .list();
    }

    private long tokensOf(UUID session) {
        return jdbc.sql("SELECT count(*) FROM identity.refresh_token WHERE session_id = ?")
                .param(session)
                .query(Long.class)
                .single();
    }
}
