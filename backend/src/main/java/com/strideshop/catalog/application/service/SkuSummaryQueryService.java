package com.strideshop.catalog.application.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.dto.SkuSummaryView;
import com.strideshop.catalog.application.port.driven.SkuSummaryReadPort;
import com.strideshop.catalog.application.port.driving.SkuSummaryQueryUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SkuSummaryQueryService implements SkuSummaryQueryUseCase {

    private final SkuSummaryReadPort skuSummaries;

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, SkuSummaryView> findPublished(Collection<UUID> skuIds) {
        if (skuIds.isEmpty()) {
            return Map.of();
        }
        return skuSummaries.findPublished(skuIds).stream()
                .collect(Collectors.toMap(SkuSummaryView::skuId, Function.identity()));
    }
}
