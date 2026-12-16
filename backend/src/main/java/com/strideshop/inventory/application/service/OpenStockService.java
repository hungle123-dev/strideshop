package com.strideshop.inventory.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driving.OpenStockUseCase;
import com.strideshop.inventory.domain.model.StockItem;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OpenStockService implements OpenStockUseCase {

    private final StockItemRepositoryPort stockItems;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void open(UUID skuId) {
        stockItems.save(StockItem.of(skuId, 0));
    }
}
