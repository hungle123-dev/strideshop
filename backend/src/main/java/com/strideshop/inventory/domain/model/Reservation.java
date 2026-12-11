package com.strideshop.inventory.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.inventory.domain.exception.ReservationNotActiveException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Hàng được giữ cho một lần checkout (FR-CHK-02..04). Tạo qua {@code StockReserver.reserveAll}; kết
 * thúc đúng một lần: {@link #commit()} sau khi trả tiền hoặc {@link #release()} khi hết hạn / đơn
 * bị huỷ.
 *
 * <p>{@code orderId} nối lần giữ hàng với đơn (mỗi đơn một lần giữ) để job hết hạn báo cho ordering
 * biết đơn nào hết hạn. Là {@link UUID} thường vì inventory không được phụ thuộc kiểu của ordering.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation extends AggregateRoot<UUID> {

    /** Thời gian giữ hàng trong lúc khách thanh toán (BD-01, FR-CHK-02). */
    public static final Duration DEFAULT_TTL = Duration.ofMinutes(15);

    private UUID id;
    private UUID orderId;
    private List<ReservationLine> lines;
    private Instant createdAt;
    private Instant expiresAt;
    private ReservationStatus status;

    @Builder
    private static Reservation rehydrate(
            UUID id,
            UUID orderId,
            List<ReservationLine> lines,
            Instant createdAt,
            Instant expiresAt,
            ReservationStatus status) {
        Reservation reservation = new Reservation();
        reservation.id = id;
        reservation.orderId = orderId;
        reservation.lines = lines == null ? List.of() : List.copyOf(lines);
        reservation.createdAt = createdAt;
        reservation.expiresAt = expiresAt;
        reservation.status = status;
        return reservation;
    }

    public static Reservation create(
            UUID orderId, List<ReservationLine> lines, Instant now, Duration ttl) {
        Preconditions.requireNonNull(orderId, "orderId");
        Preconditions.requireNonNull(lines, "lines");
        Preconditions.requireNonNull(now, "now");
        Preconditions.requireNonNull(ttl, "ttl");
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("A reservation needs at least one line");
        }
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("TTL must be positive: " + ttl);
        }
        return Reservation.builder()
                .id(UUID.randomUUID())
                .orderId(orderId)
                .lines(lines)
                .createdAt(now)
                .expiresAt(now.plus(ttl))
                .status(ReservationStatus.ACTIVE)
                .build();
    }

    /** Vẫn đang giữ hàng dù đã quá hạn: job hết hạn cần release. */
    public boolean isExpired(Instant now) {
        return status == ReservationStatus.ACTIVE && !now.isBefore(expiresAt);
    }

    public void commit() {
        finish(ReservationStatus.COMMITTED);
    }

    public void release() {
        finish(ReservationStatus.RELEASED);
    }

    public void requireActive() {
        if (status != ReservationStatus.ACTIVE) {
            throw new ReservationNotActiveException(id, status);
        }
    }

    private void finish(ReservationStatus target) {
        requireActive();
        status = target;
    }
}
