package com.strideshop.inventory.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.inventory.application.port.driven.OverdueHoldsPort;

class FindOverdueHoldsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-12T10:20:00Z");

    private final OverdueHoldsPort port = mock(OverdueHoldsPort.class);
    private final FindOverdueHoldsService service = new FindOverdueHoldsService(port);

    @Test
    void returnsWhatThePortFinds() {
        List<UUID> overdue = List.of(UUID.randomUUID(), UUID.randomUUID());
        when(port.overdueOrderIds(NOW, 50)).thenReturn(overdue);

        assertThat(service.overdueOrderIds(NOW, 50)).isEqualTo(overdue);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void batchMustBePositive(int limit) {
        assertThatThrownBy(() -> service.overdueOrderIds(NOW, limit))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(limit));
        verifyNoInteractions(port);
    }
}
