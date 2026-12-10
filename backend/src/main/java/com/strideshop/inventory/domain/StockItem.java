package com.strideshop.inventory.domain;

import com.strideshop.shared.domain.SkuId;
import java.util.Objects;

/**
 * Stock of one SKU. Aggregate root of the inventory module.
 *
 * <p>Invariant (NFR-CONS-01): {@code 0 <= reserved <= onHand}, so {@code available() >= 0}. Every
 * operation either keeps the invariant or throws without changing state.
 *
 * <table>
 *   <caption>Operations</caption>
 *   <tr><th>Operation</th><th>onHand</th><th>reserved</th><th>When</th></tr>
 *   <tr><td>reserve</td><td></td><td>+q</td><td>checkout starts</td></tr>
 *   <tr><td>release</td><td></td><td>-q</td><td>reservation expired / cancelled before payment</td></tr>
 *   <tr><td>commit</td><td>-q</td><td>-q</td><td>payment succeeded</td></tr>
 *   <tr><td>restock</td><td>+q</td><td></td><td>paid order cancelled / goods received</td></tr>
 * </table>
 *
 * <p>This class guards the rule in memory. Under concurrent requests the database enforces the same
 * rule with a conditional UPDATE and a CHECK constraint (ADR-0005).
 */
public final class StockItem {

  private final SkuId skuId;
  private int onHand;
  private int reserved;

  private StockItem(SkuId skuId, int onHand, int reserved) {
    this.skuId = Objects.requireNonNull(skuId, "skuId");
    if (onHand < 0 || reserved < 0 || reserved > onHand) {
      throw new IllegalArgumentException(
          "Invalid stock: onHand=" + onHand + ", reserved=" + reserved);
    }
    this.onHand = onHand;
    this.reserved = reserved;
  }

  public static StockItem of(SkuId skuId, int onHand) {
    return new StockItem(skuId, onHand, 0);
  }

  /** Rebuilds an item loaded from storage. */
  public static StockItem restore(SkuId skuId, int onHand, int reserved) {
    return new StockItem(skuId, onHand, reserved);
  }

  public void reserve(int quantity) {
    requirePositive(quantity);
    if (quantity > available()) {
      throw new InsufficientStockException(skuId, quantity, available());
    }
    reserved += quantity;
  }

  public void release(int quantity) {
    requirePositive(quantity);
    requireReserved(quantity);
    reserved -= quantity;
  }

  public void commit(int quantity) {
    requirePositive(quantity);
    requireReserved(quantity);
    reserved -= quantity;
    onHand -= quantity;
  }

  public void restock(int quantity) {
    requirePositive(quantity);
    onHand = Math.addExact(onHand, quantity);
  }

  /** Manual correction by an admin (stock count, damaged goods...). Cannot drop below reserved. */
  public void adjust(int delta) {
    if (delta == 0) {
      throw new IllegalArgumentException("Adjustment must not be zero");
    }
    if (delta < 0 && -delta > available()) {
      throw new InsufficientStockException(skuId, -delta, available());
    }
    onHand = Math.addExact(onHand, delta);
  }

  public int available() {
    return onHand - reserved;
  }

  /** Coarse level for public display; {@code lowThreshold} is inclusive (FR-CAT-06). */
  public StockLevel level(int lowThreshold) {
    int a = available();
    if (a == 0) {
      return StockLevel.OUT;
    }
    return a <= lowThreshold ? StockLevel.LOW : StockLevel.IN_STOCK;
  }

  public SkuId skuId() {
    return skuId;
  }

  public int onHand() {
    return onHand;
  }

  public int reserved() {
    return reserved;
  }

  private static void requirePositive(int quantity) {
    if (quantity <= 0) {
      throw new IllegalArgumentException("Quantity must be positive: " + quantity);
    }
  }

  private void requireReserved(int quantity) {
    if (quantity > reserved) {
      throw new IllegalStateException(
          "Cannot release/commit "
              + quantity
              + " of "
              + skuId
              + ": only "
              + reserved
              + " reserved");
    }
  }
}
