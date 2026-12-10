package com.strideshop.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.SkuId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReservationTest {

  private static final UUID ORDER = UUID.randomUUID();
  private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

  private static Reservation active() {
    return Reservation.create(
        ORDER, List.of(new ReservationLine(SkuId.newId(), 1)), NOW, Reservation.DEFAULT_TTL);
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
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("RESERVATION_NOT_ACTIVE");
      assertThatThrownBy(r::release).isInstanceOf(DomainException.class);
    }
    assertThat(committed.status()).isEqualTo(ReservationStatus.COMMITTED);
    assertThat(released.status()).isEqualTo(ReservationStatus.RELEASED);
  }

  @Test
  void hasIdentity_andReadOnlyLines() {
    Reservation r = active();

    assertThat(r.id()).isNotNull().isNotEqualTo(active().id());
    assertThatThrownBy(() -> r.lines().clear()).isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void create_validatesLinesAndTtl() {
    List<ReservationLine> one = List.of(new ReservationLine(SkuId.newId(), 1));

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
                    List.of(new ReservationLine(SkuId.newId(), 1)),
                    NOW,
                    Reservation.DEFAULT_TTL))
        .isInstanceOf(NullPointerException.class);
  }
}
