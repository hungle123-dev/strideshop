package com.strideshop.inventory.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.inventory.domain.exception.ReservationNotActiveException;
import com.strideshop.inventory.domain.exception.ReservationNotCommittedException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Hàng được giữ cho một lần checkout (FR-CHK-02..04). Kết thúc đúng một lần: {@link #commit()} sau
 * khi trả tiền hoặc {@link #release()} khi hết hạn / đơn bị huỷ. Hàng đã bán mà đơn bị huỷ thì
 * {@link #returnToStock()}, cũng đúng một lần (ORD-09).
 *
 * <p><b>{@link #getLines()} luôn theo {@link #SKU_ORDER}</b>, mỗi SKU một dòng, dù tạo mới hay đọc
 * lên từ DB (DB không bảo đảm thứ tự dòng). Nơi nào khóa tồn kho thì chỉ việc đi theo danh sách
 * này: mọi transaction khóa cùng một thứ tự nên không deadlock nhau.
 *
 * <p>{@code orderId} nối lần giữ hàng với đơn (mỗi đơn một lần giữ) để job hết hạn báo cho ordering
 * biết đơn nào hết hạn. Là {@link UUID} thường vì inventory không được phụ thuộc kiểu của ordering.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation extends AggregateRoot<UUID> {

    /** Thời gian giữ hàng trong lúc khách thanh toán (BD-01, FR-CHK-02). */
    public static final Duration DEFAULT_TTL = Duration.ofMinutes(15);

    /**
     * Thứ tự khóa dòng tồn kho: theo chuỗi hex của UUID, tức thứ tự byte không dấu, giống {@code
     * ORDER BY sku_id} của PostgreSQL. ({@link UUID#compareTo} so long có dấu nên khác.)
     */
    private static final Comparator<UUID> SKU_ORDER = Comparator.comparing(UUID::toString);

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
        reservation.lines = lines == null ? List.of() : inLockOrder(lines);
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

    public void commit() {
        finish(ReservationStatus.COMMITTED);
    }

    public void release() {
        finish(ReservationStatus.RELEASED);
    }

    /**
     * Đơn đã bán bị huỷ: hàng về lại kho (M4 plan D-9). Chỉ từ {@code COMMITTED}; lần gọi thứ hai
     * gặp {@code RETURNED} và dừng ở đây, nên kho không bị cộng hai lần.
     */
    public void returnToStock() {
        if (status != ReservationStatus.COMMITTED) {
            throw new ReservationNotCommittedException(id, status);
        }
        status = ReservationStatus.RETURNED;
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

    /** Gộp các dòng cùng SKU rồi sắp theo {@link #SKU_ORDER}. */
    private static List<ReservationLine> inLockOrder(List<ReservationLine> lines) {
        Map<UUID, Integer> merged = new TreeMap<>(SKU_ORDER);
        for (ReservationLine line : lines) {
            merged.merge(line.skuId(), line.quantity(), Math::addExact);
        }
        return merged.entrySet().stream()
                .map(e -> new ReservationLine(e.getKey(), e.getValue()))
                .toList();
    }
}
