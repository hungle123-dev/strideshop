package com.strideshop.inventory.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.inventory.domain.exception.ReservationNotActiveException;

class ReservationTest {

    private static final UUID ORDER = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    private static Reservation active() {
        return Reservation.create(
                ORDER,
                List.of(new ReservationLine(UUID.randomUUID(), 1)),
                NOW,
                Reservation.DEFAULT_TTL);
    }

    @Test
    void expiresAfterTtl() {
        Reservation r = active();

        assertThat(r.isExpired(NOW.plus(Duration.ofMinutes(14)))).isFalse();
        assertThat(r.isExpired(NOW.plus(Duration.ofMinutes(15)))).isTrue();
    }

    @Test
    void finishedReservation_isNeverExpired() {
        Reservation r = active();
        r.commit();

        assertThat(r.isExpired(NOW.plus(Duration.ofDays(1)))).isFalse();
    }

    @Test
    void eachTerminalOperationRunsOnce() {
        Reservation committed = active();
        committed.commit();
        Reservation released = active();
        released.release();

        for (Reservation r : List.of(committed, released)) {
            assertThatThrownBy(r::commit)
                    .isInstanceOf(ReservationNotActiveException.class)
                    .hasFieldOrPropertyWithValue("code", "RESERVATION_NOT_ACTIVE");
            assertThatThrownBy(r::release).isInstanceOf(ReservationNotActiveException.class);
        }
        assertThat(committed.getStatus()).isEqualTo(ReservationStatus.COMMITTED);
        assertThat(released.getStatus()).isEqualTo(ReservationStatus.RELEASED);
    }

    @Test
    void hasIdentity_andReadOnlyLines() {
        Reservation r = active();

        assertThat(r.getId()).isNotNull().isNotEqualTo(active().getId());
        assertThatThrownBy(() -> r.getLines().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void create_validatesLinesAndTtl() {
        List<ReservationLine> one = List.of(new ReservationLine(UUID.randomUUID(), 1));

        assertThatThrownBy(() -> Reservation.create(ORDER, List.of(), NOW, Reservation.DEFAULT_TTL))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Reservation.create(ORDER, one, NOW, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Reservation.create(ORDER, one, NOW, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requiresOrderId() {
        assertThatThrownBy(
                        () ->
                                Reservation.create(
                                        null,
                                        List.of(new ReservationLine(UUID.randomUUID(), 1)),
                                        NOW,
                                        Reservation.DEFAULT_TTL))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void builder_rebuildsStoredReservation() {
        UUID id = UUID.randomUUID();
        Reservation stored =
                Reservation.builder()
                        .id(id)
                        .orderId(ORDER)
                        .lines(List.of(new ReservationLine(UUID.randomUUID(), 2)))
                        .createdAt(NOW)
                        .expiresAt(NOW.plus(Reservation.DEFAULT_TTL))
                        .status(ReservationStatus.ACTIVE)
                        .build();

        assertThat(stored.getId()).isEqualTo(id);
        assertThat(stored.getOrderId()).isEqualTo(ORDER);
        assertThat(stored.getCreatedAt()).isEqualTo(NOW);
        assertThat(stored.isExpired(NOW.plus(Reservation.DEFAULT_TTL))).isTrue();
        assertThat(Reservation.builder().build().getLines()).isEmpty();
    }
}
