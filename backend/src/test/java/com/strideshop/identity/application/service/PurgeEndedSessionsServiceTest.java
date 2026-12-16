package com.strideshop.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.strideshop.identity.application.port.driven.EndedSessionPort;

class PurgeEndedSessionsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T20:43:00Z");
    private static final Instant BEFORE = Instant.parse("2026-11-16T20:43:00Z"); // 30 days

    private EndedSessionPort sessions;
    private PurgeEndedSessionsService service;

    @BeforeEach
    void setUp() {
        sessions = mock(EndedSessionPort.class);
        service = new PurgeEndedSessionsService(sessions);
    }

    @Test
    void deletesBatchesUntilOneComesBackShort() {
        when(sessions.deleteEndedBefore(BEFORE, 500)).thenReturn(500, 500, 12);

        assertThat(service.purge(NOW, 500, 200)).isEqualTo(1_012);
        verify(sessions, times(3)).deleteEndedBefore(BEFORE, 500);
    }

    @Test
    void stopsAfterMaxBatches() {
        when(sessions.deleteEndedBefore(BEFORE, 500)).thenReturn(500);

        assertThat(service.purge(NOW, 500, 2)).isEqualTo(1_000);
    }

    /** Nothing makes one session impossible to delete, so a failure is the database's: stop. */
    @Test
    void aFailingBatch_stopsTheRun_keepingWhatWasDeleted() {
        when(sessions.deleteEndedBefore(eq(BEFORE), anyInt()))
                .thenReturn(500)
                .thenThrow(new IllegalStateException("connection lost"));

        assertThat(service.purge(NOW, 500, 200)).isEqualTo(500);
        verify(sessions, times(2)).deleteEndedBefore(BEFORE, 500);
    }
}
