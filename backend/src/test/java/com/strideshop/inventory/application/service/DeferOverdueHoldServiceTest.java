package com.strideshop.inventory.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.inventory.application.port.driven.OverdueHoldsPort;

/** ORD-07 (REV-02): says whether an ACTIVE hold was there to defer. */
class DeferOverdueHoldServiceTest {

    private static final UUID ORDER = UUID.randomUUID();
    private static final Instant UNTIL = Instant.parse("2026-12-12T10:25:00Z");

    private final OverdueHoldsPort port = mock(OverdueHoldsPort.class);
    private final DeferOverdueHoldService service = new DeferOverdueHoldService(port);

    @Test
    void activeHold_isDeferred() {
        when(port.defer(ORDER, UNTIL)).thenReturn(true);

        assertThat(service.defer(ORDER, UNTIL)).isTrue();
    }

    @Test
    void holdAlreadyEnded_isNotDeferred() {
        when(port.defer(ORDER, UNTIL)).thenReturn(false);

        assertThat(service.defer(ORDER, UNTIL)).isFalse();
    }
}
