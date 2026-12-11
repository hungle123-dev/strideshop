package com.strideshop.inventory.domain.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.model.Reservation;
import com.strideshop.inventory.domain.model.ReservationLine;
import com.strideshop.inventory.domain.model.StockItem;

/**
 * Domain service đổi nhiều {@link StockItem} cùng một {@link Reservation} như một khối.
 *
 * <p>Mọi thao tác kiểm tra hết trước rồi mới đổi trạng thái, nên lỗi thì không object nào bị đổi
 * (all-or-nothing). Các dòng được xử lý theo thứ tự SKU tăng dần, đúng thứ tự khoá dòng trong DB
 * (M3), để tránh deadlock giữa các checkout đồng thời.
 */
public class StockReserver {

    /**
     * Thứ tự tăng dần theo chuỗi hex của UUID, tức thứ tự byte không dấu, giống cách PostgreSQL sắp
     * cột {@code uuid}. ({@link UUID#compareTo} so long có dấu nên khác.)
     */
    static final Comparator<UUID> SKU_ORDER = Comparator.comparing(UUID::toString);

    /** Giữ hàng cho mọi dòng của đơn, hoặc không giữ dòng nào (FR-CHK-02, FR-CHK-03). */
    public Reservation reserveAll(
            UUID orderId,
            List<ReservationLine> lines,
            Collection<StockItem> stockItems,
            Instant now,
            Duration ttl) {
        List<ReservationLine> sorted = mergeAndSort(lines);
        Map<UUID, StockItem> stock = index(stockItems, sorted);
        List<StockShortageException.Shortage> shortages = new ArrayList<>();
        for (ReservationLine line : sorted) {
            StockItem item = stock.get(line.skuId());
            if (line.quantity() > item.available()) {
                shortages.add(
                        new StockShortageException.Shortage(
                                line.skuId(), line.quantity(), item.available()));
            }
        }
        if (!shortages.isEmpty()) {
            throw new StockShortageException(shortages);
        }
        Reservation reservation = Reservation.create(orderId, sorted, now, ttl);
        for (ReservationLine line : sorted) {
            stock.get(line.skuId()).reserve(line.quantity());
        }
        return reservation;
    }

    /** Thanh toán thành công: hàng đang giữ được trừ khỏi tồn kho. */
    public void commit(Reservation reservation, Collection<StockItem> stockItems) {
        Map<UUID, StockItem> stock = prepare(reservation, stockItems);
        reservation.commit();
        reservation.getLines().forEach(l -> stock.get(l.skuId()).commit(l.quantity()));
    }

    /** Giữ hàng hết hạn hoặc đơn bị huỷ trước khi trả tiền: hàng được mở bán lại. */
    public void release(Reservation reservation, Collection<StockItem> stockItems) {
        Map<UUID, StockItem> stock = prepare(reservation, stockItems);
        reservation.release();
        reservation.getLines().forEach(l -> stock.get(l.skuId()).release(l.quantity()));
    }

    private static Map<UUID, StockItem> prepare(
            Reservation reservation, Collection<StockItem> stockItems) {
        Preconditions.requireNonNull(reservation, "reservation");
        reservation.requireActive();
        return index(stockItems, reservation.getLines());
    }

    /**
     * Gộp các dòng cùng SKU và sắp theo {@link #SKU_ORDER}: mọi nơi khoá nhiều dòng tồn kho (bộ nhớ
     * hay DB) đi theo cùng thứ tự này để không deadlock.
     */
    public static List<ReservationLine> mergeAndSort(List<ReservationLine> lines) {
        Map<UUID, Integer> merged = new TreeMap<>(SKU_ORDER);
        for (ReservationLine line : lines) {
            merged.merge(line.skuId(), line.quantity(), Math::addExact);
        }
        return merged.entrySet().stream()
                .map(e -> new ReservationLine(e.getKey(), e.getValue()))
                .toList();
    }

    private static Map<UUID, StockItem> index(
            Collection<StockItem> stockItems, List<ReservationLine> lines) {
        Preconditions.requireNonNull(stockItems, "stockItems");
        Map<UUID, StockItem> stock =
                stockItems.stream()
                        .collect(
                                Collectors.toMap(
                                        StockItem::getSkuId,
                                        Function.identity(),
                                        (x, y) -> x,
                                        HashMap::new));
        for (ReservationLine line : lines) {
            if (!stock.containsKey(line.skuId())) {
                throw new IllegalArgumentException("No stock item loaded for SKU " + line.skuId());
            }
        }
        return stock;
    }
}
