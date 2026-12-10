package com.strideshop.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.SkuId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** FR-CHK-02..04, NFR-CONS-01. */
class StockReserverTest {

  private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
  private static final Duration TTL = Reservation.DEFAULT_TTL;

  private static final UUID ORDER = UUID.randomUUID();

  private final StockReserver reserver = new StockReserver();

  private static SkuId sku(String uuid) {
    return new SkuId(UUID.fromString(uuid));
  }

  private static final SkuId A = sku("00000000-0000-0000-0000-00000000000a");
  private static final SkuId B = sku("00000000-0000-0000-0000-00000000000b");

  /** Negative as a signed long: Java's UUID.compareTo would put it first. */
  private static final SkuId HIGH = sku("80000000-0000-0000-0000-000000000000");

  @Nested
  class ReserveAll {
    @Test
    void reservesEveryLine_andReturnsActiveReservation() {
      StockItem a = StockItem.of(A, 10);
      StockItem b = StockItem.of(B, 3);

      Reservation r =
          reserver.reserveAll(
              ORDER,
              List.of(new ReservationLine(B, 3), new ReservationLine(A, 2)),
              List.of(a, b),
              NOW,
              TTL);

      assertThat(a.reserved()).isEqualTo(2);
      assertThat(b.reserved()).isEqualTo(3);
      assertThat(r.status()).isEqualTo(ReservationStatus.ACTIVE);
      assertThat(r.orderId()).isEqualTo(ORDER);
      assertThat(r.createdAt()).isEqualTo(NOW);
      assertThat(r.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
    }

    @Test
    void linesAreSortedBySkuId_inDatabaseOrder() {
      Reservation r =
          reserver.reserveAll(
              ORDER,
              List.of(
                  new ReservationLine(HIGH, 1),
                  new ReservationLine(B, 1),
                  new ReservationLine(A, 1)),
              List.of(StockItem.of(A, 5), StockItem.of(B, 5), StockItem.of(HIGH, 5)),
              NOW,
              TTL);

      assertThat(r.lines()).extracting(ReservationLine::skuId).containsExactly(A, B, HIGH);
    }

    @Test
    void duplicateSkuLines_areMerged() {
      StockItem a = StockItem.of(A, 5);

      Reservation r =
          reserver.reserveAll(
              ORDER,
              List.of(new ReservationLine(A, 2), new ReservationLine(A, 3)),
              List.of(a),
              NOW,
              TTL);

      assertThat(r.lines()).containsExactly(new ReservationLine(A, 5));
      assertThat(a.reserved()).isEqualTo(5);
    }

    @Test
    void anyShortage_changesNothing_andReportsEveryShortSku() {
      StockItem a = StockItem.of(A, 1);
      StockItem b = StockItem.of(B, 10);
      StockItem high = StockItem.restore(HIGH, 4, 3); // available 1

      assertThatThrownBy(
              () ->
                  reserver.reserveAll(
                      ORDER,
                      List.of(
                          new ReservationLine(A, 2),
                          new ReservationLine(B, 2),
                          new ReservationLine(HIGH, 2)),
                      List.of(a, b, high),
                      NOW,
                      TTL))
          .isInstanceOfSatisfying(
              StockShortageException.class,
              e -> {
                assertThat(e.code()).isEqualTo("INSUFFICIENT_STOCK");
                assertThat(e.shortages())
                    .containsExactly(
                        new StockShortageException.Shortage(A, 2, 1),
                        new StockShortageException.Shortage(HIGH, 2, 1));
              });

      assertThat(a.reserved()).isZero();
      assertThat(b.reserved()).isZero(); // B had enough but must not be touched
      assertThat(high.reserved()).isEqualTo(3);
    }

    @Test
    void unknownSku_isAProgrammingError() {
      assertThatThrownBy(
              () ->
                  reserver.reserveAll(
                      ORDER,
                      List.of(new ReservationLine(A, 1)),
                      List.of(StockItem.of(B, 5)),
                      NOW,
                      TTL))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void inputsAreValidated() {
      List<StockItem> items = List.of(StockItem.of(A, 5));

      assertThatThrownBy(() -> reserver.reserveAll(ORDER, List.of(), items, NOW, TTL))
          .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(
              () ->
                  reserver.reserveAll(
                      ORDER, List.of(new ReservationLine(A, 1)), items, NOW, Duration.ZERO))
          .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> new ReservationLine(A, 0))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Nested
  class ReleaseAndCommit {
    private final StockItem a = StockItem.of(A, 10);
    private final StockItem b = StockItem.of(B, 10);

    private Reservation reserve() {
      return reserver.reserveAll(
          ORDER,
          List.of(new ReservationLine(A, 2), new ReservationLine(B, 1)),
          List.of(a, b),
          NOW,
          TTL);
    }

    @Test
    void release_givesStockBack() {
      Reservation r = reserve();

      reserver.release(r, List.of(a, b));

      assertThat(r.status()).isEqualTo(ReservationStatus.RELEASED);
      assertThat(a.reserved()).isZero();
      assertThat(a.onHand()).isEqualTo(10);
      assertThat(b.available()).isEqualTo(10);
    }

    @Test
    void commit_takesStockOutOfOnHand() {
      Reservation r = reserve();

      reserver.commit(r, List.of(a, b));

      assertThat(r.status()).isEqualTo(ReservationStatus.COMMITTED);
      assertThat(a.reserved()).isZero();
      assertThat(a.onHand()).isEqualTo(8);
      assertThat(b.onHand()).isEqualTo(9);
    }

    @Test
    void secondReleaseOrCommit_isRejected_withoutTouchingStock() {
      Reservation released = reserve();
      reserver.release(released, List.of(a, b));

      assertThatThrownBy(() -> reserver.release(released, List.of(a, b)))
          .isInstanceOf(DomainException.class)
          .extracting(e -> ((DomainException) e).code())
          .isEqualTo("RESERVATION_NOT_ACTIVE");
      assertThatThrownBy(() -> reserver.commit(released, List.of(a, b)))
          .isInstanceOf(DomainException.class);
      assertThat(a.onHand()).isEqualTo(10);
      assertThat(a.reserved()).isZero();
    }

    @Test
    void missingStockItem_isRejected_beforeAnyChange() {
      Reservation r = reserve();

      assertThatThrownBy(() -> reserver.commit(r, List.of(a)))
          .isInstanceOf(IllegalArgumentException.class);
      assertThat(r.status()).isEqualTo(ReservationStatus.ACTIVE);
      assertThat(a.reserved()).isEqualTo(2);
    }
  }

  @Test
  void shortageMessage_namesEachSku() {
    var e = new StockShortageException(List.of(new StockShortageException.Shortage(A, 2, 1)));

    assertThat(e.getMessage())
        .isEqualTo("Not enough stock for " + A + " (requested 2, available 1)");
  }

  @Test
  void finishedReservation_isRejectedBeforeLookingAtStock() {
    StockItem a = StockItem.of(A, 5);
    Reservation r =
        reserver.reserveAll(ORDER, List.of(new ReservationLine(A, 1)), List.of(a), NOW, TTL);
    reserver.release(r, List.of(a));

    assertThatThrownBy(() -> reserver.commit(r, List.of()))
        .isInstanceOf(DomainException.class)
        .extracting(e -> ((DomainException) e).code())
        .isEqualTo("RESERVATION_NOT_ACTIVE");
  }
}
