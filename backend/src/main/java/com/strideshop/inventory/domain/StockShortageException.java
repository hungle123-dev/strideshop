package com.strideshop.inventory.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.SkuId;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One or more SKUs of a checkout lack stock. Lists every short SKU so the cart can show them all at
 * once (FR-CHK-03). Maps to HTTP 409 {@code INSUFFICIENT_STOCK}.
 */
public class StockShortageException extends DomainException {

  public record Shortage(SkuId skuId, int requested, int available) {}

  private final List<Shortage> shortages;

  public StockShortageException(List<Shortage> shortages) {
    super(
        "INSUFFICIENT_STOCK",
        shortages.stream()
            .map(
                s ->
                    s.skuId()
                        + " (requested "
                        + s.requested()
                        + ", available "
                        + s.available()
                        + ")")
            .collect(Collectors.joining(", ", "Not enough stock for ", "")));
    this.shortages = List.copyOf(shortages);
  }

  public List<Shortage> shortages() {
    return shortages;
  }
}
