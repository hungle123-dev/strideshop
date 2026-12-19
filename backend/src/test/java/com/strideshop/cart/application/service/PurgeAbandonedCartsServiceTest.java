package com.strideshop.cart.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.strideshop.cart.application.port.driven.AbandonedCartPort;
import com.strideshop.cart.application.port.driven.AbandonedCartPort.Candidate;
import com.strideshop.cart.application.port.driven.MergedCartsPort;
import com.strideshop.cart.application.port.driving.PurgeAbandonedCartsUseCase.PurgeRun;

class PurgeAbandonedCartsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T20:23:00Z");
    private static final Instant BEFORE = Instant.parse("2026-11-16T20:23:00Z"); // 30 days

    private AbandonedCartPort carts;
    private MergedCartsPort mergedCarts;
    private PurgeAbandonedCartsService service;

    @BeforeEach
    void setUp() {
        carts = mock(AbandonedCartPort.class);
        mergedCarts = mock(MergedCartsPort.class);
        service = new PurgeAbandonedCartsService(carts, mergedCarts);
    }

    @Test
    void cartsUntouchedForThirtyDays_areDeleted_batchAfterBatch() {
        List<Candidate> first = candidates(2);
        List<Candidate> second = candidates(1);
        when(carts.findGuestCartsNotChangedSince(eq(BEFORE), isNull(), eq(2))).thenReturn(first);
        when(carts.findGuestCartsNotChangedSince(BEFORE, first.getLast(), 2)).thenReturn(second);
        when(carts.deleteGuestCartsNotChangedSince(anyCollection(), eq(BEFORE))).thenReturn(2, 1);

        PurgeRun run = service.purge(NOW, 2, 10);

        assertThat(run).isEqualTo(new PurgeRun(3, 0));
        verify(carts).deleteGuestCartsNotChangedSince(ids(first), BEFORE);
        verify(carts).deleteGuestCartsNotChangedSince(ids(second), BEFORE);
    }

    @Test
    void aBatchThatFails_isCounted_andTheRunGoesOnWithTheNextOne() {
        List<Candidate> first = candidates(2);
        List<Candidate> second = candidates(1);
        when(carts.findGuestCartsNotChangedSince(eq(BEFORE), isNull(), eq(2))).thenReturn(first);
        when(carts.findGuestCartsNotChangedSince(BEFORE, first.getLast(), 2)).thenReturn(second);
        when(carts.deleteGuestCartsNotChangedSince(ids(first), BEFORE))
                .thenThrow(new IllegalStateException("deadlock detected"));
        when(carts.deleteGuestCartsNotChangedSince(ids(second), BEFORE)).thenReturn(1);

        PurgeRun run = service.purge(NOW, 2, 10);

        assertThat(run).isEqualTo(new PurgeRun(1, 1));
    }

    @Test
    void stopsAfterMaxBatches_theRestWaitsForTheNextNight() {
        when(carts.findGuestCartsNotChangedSince(any(), any(), anyInt()))
                .thenAnswer(call -> candidates(2));
        when(carts.deleteGuestCartsNotChangedSince(anyCollection(), eq(BEFORE))).thenReturn(2);

        PurgeRun run = service.purge(NOW, 2, 3);

        assertThat(run.deleted()).isEqualTo(6);
    }

    @Test
    void nothingOld_touchesNothing() {
        when(carts.findGuestCartsNotChangedSince(eq(BEFORE), isNull(), eq(500)))
                .thenReturn(List.of());

        assertThat(service.purge(NOW, 500, 200)).isEqualTo(new PurgeRun(0, 0));
        verify(carts, never()).deleteGuestCartsNotChangedSince(anyCollection(), any());
    }

    private static List<Candidate> candidates(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> new Candidate(UUID.randomUUID(), BEFORE.minusSeconds(60 - i)))
                .toList();
    }

    private static List<UUID> ids(List<Candidate> candidates) {
        return candidates.stream().map(Candidate::id).toList();
    }
}
