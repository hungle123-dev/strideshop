package com.strideshop.inventory.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.strideshop.inventory.domain.exception.ReservationNotActiveException;
import com.strideshop.inventory.domain.exception.ReservationNotCommittedException;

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

        assertThat(r.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
    }

    @Test
    void finishedReservation_isNeverExpired() {
        Reservation r = active();
        r.commit();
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

    /** ORD-09, M4 plan D-9: a sold hold goes back on the shelf once. */
    @Test
    void soldHold_returnsToStock_once() {
        Reservation sold = active();
        sold.commit();

        sold.returnToStock();

        assertThat(sold.getStatus()).isEqualTo(ReservationStatus.RETURNED);
        assertThatThrownBy(sold::returnToStock)
                .isInstanceOf(ReservationNotCommittedException.class)
                .hasFieldOrPropertyWithValue("code", "RESERVATION_NOT_COMMITTED")
                .hasMessageContaining("RETURNED");
        assertThatThrownBy(sold::release).isInstanceOf(ReservationNotActiveException.class);
        assertThatThrownBy(sold::commit).isInstanceOf(ReservationNotActiveException.class);
        assertThat(sold.getStatus()).isEqualTo(ReservationStatus.RETURNED);
    }

    @Test
    void unsoldHold_cannotReturnToStock() {
        Reservation held = active();
        Reservation released = active();
        released.release();

        for (Reservation r : List.of(held, released)) {
            ReservationStatus before = r.getStatus();
            assertThatThrownBy(r::returnToStock)
                    .isInstanceOf(ReservationNotCommittedException.class)
                    .hasMessageContaining(before.name());
            assertThat(r.getStatus()).isEqualTo(before);
        }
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
        assertThat(stored.getExpiresAt()).isEqualTo(NOW.plus(Reservation.DEFAULT_TTL));
        assertThat(Reservation.builder().build().getLines()).isEmpty();
    }

    /**
     * The order every transaction locks stock rows in (no deadlock). Rows come back from the
     * database in any order, so rebuilding a stored hold sorts them too.
     */
    @Test
    void lines_areInDatabaseSkuOrder_bothWhenCreatedAndWhenReadBack() {
        UUID low = UUID.fromString("10000000-0000-0000-0000-000000000000");
        // negative as a signed long: UUID.compareTo would put it first, PostgreSQL puts it last
        UUID high = UUID.fromString("80000000-0000-0000-0000-000000000000");
        List<ReservationLine> unsorted =
                List.of(new ReservationLine(high, 1), new ReservationLine(low, 2));

        Reservation created = Reservation.create(ORDER, unsorted, NOW, Reservation.DEFAULT_TTL);
        Reservation readBack = Reservation.builder().lines(unsorted).build();

        assertThat(created.getLines())
                .containsExactly(new ReservationLine(low, 2), new ReservationLine(high, 1));
        assertThat(readBack.getLines()).isEqualTo(created.getLines());
    }

    @Test
    void sameSkuTwice_isOneLine() {
        UUID sku = UUID.randomUUID();

        Reservation r =
                Reservation.create(
                        ORDER,
                        List.of(new ReservationLine(sku, 2), new ReservationLine(sku, 3)),
                        NOW,
                        Reservation.DEFAULT_TTL);

        assertThat(r.getLines()).containsExactly(new ReservationLine(sku, 5));
    }
}
