package com.strideshop.shared.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identity of a sellable SKU (one colorway in one size). Lives in the shared kernel because several
 * modules reference SKUs by id only (catalog, inventory, cart, ordering) — they never share the
 * {@code Sku} entity itself.
 */
public record SkuId(UUID value) {

  public SkuId {
    Objects.requireNonNull(value, "value");
  }

  public static SkuId newId() {
    return new SkuId(UUID.randomUUID());
  }

  @Override
  public String toString() {
    return value.toString();
  }
}
