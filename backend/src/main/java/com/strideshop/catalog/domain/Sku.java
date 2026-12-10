package com.strideshop.catalog.domain;

import com.strideshop.shared.domain.SkuId;
import java.util.Objects;

/** One colorway in one size: the unit that is stocked and bought. Part of the Product aggregate. */
public final class Sku {

  private final SkuId id;
  private final String code;
  private final Size size;

  Sku(SkuId id, ArticleCode colorwayCode, Size size) {
    this.id = Objects.requireNonNull(id, "id");
    this.size = Objects.requireNonNull(size, "size");
    this.code = colorwayCode.value() + "-" + size.label().replaceAll("[^A-Za-z0-9.]", "_");
  }

  public SkuId id() {
    return id;
  }

  /** Human-readable unique code, e.g. {@code KK3189-42}. */
  public String code() {
    return code;
  }

  public Size size() {
    return size;
  }

  @Override
  public String toString() {
    return code;
  }
}
