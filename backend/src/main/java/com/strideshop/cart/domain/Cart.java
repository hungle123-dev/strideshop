package com.strideshop.cart.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.SkuId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Shopping cart of a guest or a customer (FR-CART-01..04). Aggregate root of the cart module.
 *
 * <p>Invariant: one line per SKU, each with quantity 1..{@link CartLine#MAX_QUANTITY}. Lines keep
 * the order they were first added in. A failing operation leaves the cart unchanged.
 */
public final class Cart {

  private final CartId id;
  private final UUID customerId; // null = guest
  private final Map<SkuId, CartLine> lines = new LinkedHashMap<>();
  private Instant updatedAt;

  private Cart(CartId id, UUID customerId, Instant now) {
    this.id = id;
    this.customerId = customerId;
    this.updatedAt = Objects.requireNonNull(now, "now");
  }

  public static Cart forGuest(Instant now) {
    return new Cart(CartId.newId(), null, now);
  }

  public static Cart forCustomer(UUID customerId, Instant now) {
    return new Cart(CartId.newId(), Objects.requireNonNull(customerId, "customerId"), now);
  }

  /** Adds to the existing quantity of the SKU, if any. */
  public void addItem(SkuId skuId, int quantity, Instant now) {
    Objects.requireNonNull(skuId, "skuId");
    if (quantity < 1) {
      throw new IllegalArgumentException("Quantity must be positive: " + quantity);
    }
    put(new CartLine(skuId, Math.addExact(quantityOf(skuId), quantity)), now);
  }

  public void changeQuantity(SkuId skuId, int quantity, Instant now) {
    if (!lines.containsKey(skuId)) {
      throw new DomainException("CART_ITEM_NOT_FOUND", "SKU " + skuId + " is not in the cart");
    }
    put(new CartLine(skuId, quantity), now);
  }

  /** Returns whether a line was removed; removing a missing SKU is a no-op. */
  public boolean removeItem(SkuId skuId, Instant now) {
    boolean removed = lines.remove(skuId) != null;
    if (removed) {
      touch(now);
    }
    return removed;
  }

  public void clear(Instant now) {
    lines.clear();
    touch(now);
  }

  /**
   * Adds the guest cart's lines into this one when the guest signs in (FR-CART-04), capping each
   * SKU at the limit. The other cart is not changed. Returns the SKUs that were capped.
   */
  public List<SkuId> mergeFrom(Cart other, Instant now) {
    Objects.requireNonNull(other, "other");
    if (other == this || other.id.equals(id)) {
      throw new IllegalArgumentException("Cannot merge a cart into itself");
    }
    List<SkuId> capped = new ArrayList<>();
    for (CartLine line : other.lines.values()) {
      int wanted = quantityOf(line.skuId()) + line.quantity();
      if (wanted > CartLine.MAX_QUANTITY) {
        capped.add(line.skuId());
      }
      lines.put(line.skuId(), new CartLine(line.skuId(), Math.min(wanted, CartLine.MAX_QUANTITY)));
    }
    touch(now);
    return List.copyOf(capped);
  }

  public int quantityOf(SkuId skuId) {
    CartLine line = lines.get(skuId);
    return line == null ? 0 : line.quantity();
  }

  public int totalQuantity() {
    return lines.values().stream().mapToInt(CartLine::quantity).sum();
  }

  public boolean isEmpty() {
    return lines.isEmpty();
  }

  private void put(CartLine line, Instant now) {
    Objects.requireNonNull(now, "now");
    lines.put(line.skuId(), line);
    updatedAt = now;
  }

  private void touch(Instant now) {
    updatedAt = Objects.requireNonNull(now, "now");
  }

  public CartId id() {
    return id;
  }

  public Optional<UUID> customerId() {
    return Optional.ofNullable(customerId);
  }

  public List<CartLine> lines() {
    return List.copyOf(lines.values());
  }

  public Instant updatedAt() {
    return updatedAt;
  }
}
