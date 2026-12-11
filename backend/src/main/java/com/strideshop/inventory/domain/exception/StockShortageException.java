package com.strideshop.inventory.domain.exception;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.strideshop.common.domain.error.ResourceConflictException;

import lombok.Getter;

/**
 * Một hoặc nhiều SKU của lần checkout không đủ hàng. Liệt kê mọi SKU thiếu để giỏ hàng báo hết một
 * lần (FR-CHK-03).
 */
@Getter
public class StockShortageException extends ResourceConflictException {

    public record Shortage(UUID skuId, int requested, int available) {}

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

    /** Client đánh dấu từng dòng thiếu trong giỏ (FR-CHK-03). */
    @Override
    public Map<String, Object> details() {
        return Map.of("shortages", shortages);
    }
}
