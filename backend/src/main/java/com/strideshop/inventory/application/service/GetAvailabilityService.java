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

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetAvailabilityService implements GetAvailabilityUseCase {

    private static final int FEW_SIZES = 5;
    private static final int FEW_PAIRS = 10;

    private final StockItemRepositoryPort stockItems;

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Availability> levelsOf(Collection<UUID> skuIds) {
        return levels(skuIds, false);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Availability> forColorway(Collection<UUID> skuIds) {
        return levels(skuIds, true);
    }

    private Map<UUID, Availability> levels(Collection<UUID> skuIds, boolean colorway) {
        Map<UUID, Availability> levels = new LinkedHashMap<>();
        skuIds.forEach(id -> levels.put(id, Availability.OUT));
        int sizes = 0;
        long pairs = 0;
        for (StockItem item : stockItems.findBySkuIds(skuIds)) {
            int available = item.available();
            if (available > 0) {
                levels.put(item.getSkuId(), Availability.IN_STOCK);
                sizes++;
                pairs += available;
            }
        }
        if (colorway && (sizes < FEW_SIZES || pairs < FEW_PAIRS)) {
            levels.replaceAll((id, level) -> level == Availability.OUT ? level : Availability.LOW);
        }
        return levels;
    }
}
