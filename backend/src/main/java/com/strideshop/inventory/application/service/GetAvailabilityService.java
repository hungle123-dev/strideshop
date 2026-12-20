package com.strideshop.inventory.application.service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.dto.Availability;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driving.GetAvailabilityUseCase;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.domain.service.ColorwayStock;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetAvailabilityService implements GetAvailabilityUseCase {

    private final StockItemRepositoryPort stockItems;

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Availability> levelsOf(Collection<UUID> skuIds) {
        Map<UUID, Availability> levels = new LinkedHashMap<>();
        skuIds.forEach(id -> levels.put(id, Availability.OUT));
        for (StockItem item : stockItems.findBySkuIds(skuIds)) {
            if (item.available() > 0) levels.put(item.getSkuId(), Availability.IN_STOCK);
        }
        return levels;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Availability> forColorway(Collection<UUID> skuIds) {
        Map<UUID, Availability> levels = new LinkedHashMap<>();
        ColorwayStock.levels(skuIds, stockItems.findBySkuIds(skuIds))
                .forEach((id, level) -> levels.put(id, Availability.valueOf(level.name())));
        return levels;
    }
}
