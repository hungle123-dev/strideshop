package com.strideshop.inventory.application.service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.dto.Availability;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driving.GetAvailabilityUseCase;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.domain.model.StockLevel;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetAvailabilityService implements GetAvailabilityUseCase {

    /** Ngưỡng "sắp hết" (FR-CAT-06) để M6; tới lúc đó chỉ phân biệt còn / hết. */
    static final int LOW_THRESHOLD = 0;

    private final StockItemRepositoryPort stockItems;

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Availability> levelsOf(Collection<UUID> skuIds) {
        Map<UUID, StockItem> stock =
                stockItems.findBySkuIds(skuIds).stream()
                        .collect(Collectors.toMap(StockItem::getSkuId, Function.identity()));
        Map<UUID, Availability> levels = new LinkedHashMap<>();
        for (UUID skuId : skuIds) {
            StockItem item = stock.get(skuId);
            StockLevel level = item == null ? StockLevel.OUT : item.level(LOW_THRESHOLD);
            levels.put(skuId, Availability.valueOf(level.name()));
        }
        return levels;
    }
}
