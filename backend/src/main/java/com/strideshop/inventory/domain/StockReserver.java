package com.strideshop.inventory.domain;

import com.strideshop.shared.domain.SkuId;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Domain service that changes several {@link StockItem}s and a {@link Reservation} as one unit.
 *
 * <p>Every operation checks everything first and only then changes state, so a failure leaves all
 * objects untouched (all-or-nothing). Lines are processed in ascending SKU order — the same order
 * the database rows will be locked in (M3), which avoids deadlocks between concurrent checkouts.
 */
public final class StockReserver {

  /**
   * Ascending order of the UUID's hex text, i.e. unsigned byte order — the order PostgreSQL sorts
   * {@code uuid} columns in. ({@link java.util.UUID#compareTo} compares signed longs and differs.)
   */
  static final Comparator<SkuId> SKU_ORDER = Comparator.comparing(id -> id.value().toString());

  /** Holds stock for every line of the order, or for none of them (FR-CHK-02, FR-CHK-03). */
  public Reservation reserveAll(
      UUID orderId,
      List<ReservationLine> lines,
      Collection<StockItem> stockItems,
      Instant now,
      Duration ttl) {
    Objects.requireNonNull(lines, "lines");
    List<ReservationLine> sorted = mergeAndSort(lines);
    Map<SkuId, StockItem> stock = index(stockItems, sorted);

    List<StockShortageException.Shortage> shortages = new ArrayList<>();
    for (ReservationLine line : sorted) {
      StockItem item = stock.get(line.skuId());
      if (line.quantity() > item.available()) {
        shortages.add(
            new StockShortageException.Shortage(line.skuId(), line.quantity(), item.available()));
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

  /** Payment succeeded: the held stock leaves the warehouse count. */
  public void commit(Reservation reservation, Collection<StockItem> stockItems) {
    Map<SkuId, StockItem> stock = prepare(reservation, stockItems);
    reservation.commit();
    reservation.lines().forEach(l -> stock.get(l.skuId()).commit(l.quantity()));
  }

  /** Reservation expired or order cancelled before payment: the stock is available again. */
  public void release(Reservation reservation, Collection<StockItem> stockItems) {
    Map<SkuId, StockItem> stock = prepare(reservation, stockItems);
    reservation.release();
    reservation.lines().forEach(l -> stock.get(l.skuId()).release(l.quantity()));
  }

  private static Map<SkuId, StockItem> prepare(
      Reservation reservation, Collection<StockItem> stockItems) {
    Objects.requireNonNull(reservation, "reservation");
    reservation.requireActive();
    return index(stockItems, reservation.lines());
  }

  private static List<ReservationLine> mergeAndSort(List<ReservationLine> lines) {
    Map<SkuId, Integer> merged = new TreeMap<>(SKU_ORDER);
    for (ReservationLine line : lines) {
      merged.merge(line.skuId(), line.quantity(), Math::addExact);
    }
    return merged.entrySet().stream()
        .map(e -> new ReservationLine(e.getKey(), e.getValue()))
        .toList();
  }

  private static Map<SkuId, StockItem> index(
      Collection<StockItem> stockItems, List<ReservationLine> lines) {
    Objects.requireNonNull(stockItems, "stockItems");
    Map<SkuId, StockItem> stock =
        stockItems.stream()
            .collect(
                Collectors.toMap(StockItem::skuId, Function.identity(), (x, y) -> x, HashMap::new));
    for (ReservationLine line : lines) {
      if (!stock.containsKey(line.skuId())) {
        throw new IllegalArgumentException("No stock item loaded for SKU " + line.skuId());
      }
    }
    return stock;
  }
}
