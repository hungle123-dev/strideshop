package com.strideshop.inventory.application.service;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.dto.StockView;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driving.GetStockUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetStockService implements GetStockUseCase {

    private final StockItemRepositoryPort stockItems;

    @Override
    @Transactional(readOnly = true)
    public List<StockView> of(Collection<UUID> skuIds) {
        return stockItems.findBySkuIds(skuIds).stream().map(StockView::of).toList();
    }
}
