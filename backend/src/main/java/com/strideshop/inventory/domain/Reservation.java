package com.strideshop.inventory.domain;

import com.strideshop.shared.domain.DomainException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Stock held for one checkout (FR-CHK-02..04). Created by {@link StockReserver#reserveAll}; ends
 * exactly once, either {@link #commit() committed} after payment or {@link #release() released}
 * when it expires or the order is cancelled.
 *
 * <p>This aggregate only tracks its own state; {@link StockReserver} changes the {@link StockItem}s
 * together with it.
 *
 * <p>{@code orderId} links the hold to its order (one reservation per order) so that the expiry job
 * can tell ordering which order to expire. It is a plain {@link UUID}: inventory must not depend on
 * the ordering module's types.
 */
public final class Reservation {

  /** How long stock is held while the customer pays (BD-01, FR-CHK-02). */
  public static final Duration DEFAULT_TTL = Duration.ofMinutes(15);

  private final ReservationId id;
  private final UUID orderId;
  private final List<ReservationLine> lines;
  private final Instant createdAt;
  private final Instant expiresAt;
  private ReservationStatus status = ReservationStatus.ACTIVE;

  private Reservation(UUID orderId, List<ReservationLine> lines, Instant now, Duration ttl) {
    this.id = ReservationId.newId();
    this.orderId = orderId;
    this.lines = List.copyOf(lines);
    this.createdAt = now;
    this.expiresAt = now.plus(ttl);
  }

  static Reservation create(UUID orderId, List<ReservationLine> lines, Instant now, Duration ttl) {
    Objects.requireNonNull(orderId, "orderId");
    Objects.requireNonNull(lines, "lines");
    Objects.requireNonNull(now, "now");
    Objects.requireNonNull(ttl, "ttl");
    if (lines.isEmpty()) {
      throw new IllegalArgumentException("A reservation needs at least one line");
    }
    if (ttl.isZero() || ttl.isNegative()) {
      throw new IllegalArgumentException("TTL must be positive: " + ttl);
    }
    return new Reservation(orderId, lines, now, ttl);
  }

  /** Still holding stock past its deadline: the expiry job should release it. */
  public boolean isExpired(Instant now) {
    return status == ReservationStatus.ACTIVE && !now.isBefore(expiresAt);
  }

  void commit() {
    finish(ReservationStatus.COMMITTED);
  }

  void release() {
    finish(ReservationStatus.RELEASED);
  }

  void requireActive() {
    if (status != ReservationStatus.ACTIVE) {
      throw new DomainException(
          "RESERVATION_NOT_ACTIVE", "Reservation " + id.value() + " is already " + status);
    }
  }

  private void finish(ReservationStatus target) {
    requireActive();
    status = target;
  }

  public ReservationId id() {
    return id;
  }

  public UUID orderId() {
    return orderId;
  }

  public List<ReservationLine> lines() {
    return lines;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public Instant expiresAt() {
    return expiresAt;
  }

  public ReservationStatus status() {
    return status;
  }
}
