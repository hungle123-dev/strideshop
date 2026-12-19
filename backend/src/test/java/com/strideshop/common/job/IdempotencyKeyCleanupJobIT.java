package com.strideshop.common.job;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.support.IntegrationTest;

/**
 * ORD-07 (FR-CHK-05, M3 plan D-3) on PostgreSQL: the hourly job deletes keys older than a day,
 * stuck {@code IN_PROGRESS} ones included, and runs through its ShedLock row.
 */
@IntegrationTest
class IdempotencyKeyCleanupJobIT {

    @Autowired IdempotencyKeyCleanupJob job;
    @Autowired JdbcClient jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.sql("DELETE FROM common.idempotency_key").update();
        jdbc.sql("DELETE FROM common.shedlock").update();
    }

    @Test
    void keysOlderThanADay_areDeleted_recentOnesKept() {
        insertKey(Instant.now().minus(Duration.ofHours(25)));
        UUID recent = insertKey(Instant.now().minus(Duration.ofHours(1)));

        job.run();

        assertThat(
                        jdbc.sql("SELECT idempotency_key FROM common.idempotency_key")
                                .query(UUID.class)
                                .list())
                .containsExactly(recent);
        // only this job's row: other ITs share the container and may leave their own locks
        assertThat(
                        jdbc.sql(
                                        "SELECT count(*) FROM common.shedlock"
                                                + " WHERE name = 'idempotency-key-cleanup'")
                                .query(Long.class)
                                .single())
                .isOne();
    }

    private UUID insertKey(Instant createdAt) {
        UUID key = UUID.randomUUID();
        jdbc.sql(
                        "INSERT INTO common.idempotency_key (idempotency_key, endpoint,"
                                + " request_hash, status, created_at) VALUES (?, 'POST"
                                + " /api/v1/checkout/orders', ?, 'IN_PROGRESS', ?)")
                .params(key, "a".repeat(64), Timestamp.from(createdAt))
                .update();
        return key;
    }
}
