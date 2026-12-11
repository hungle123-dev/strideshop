package com.strideshop.inventory.infrastructure.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.infrastructure.persistence.entity.StockItemJpaEntity;
import com.strideshop.inventory.infrastructure.persistence.repository.StockItemJpaRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class StockItemPersistenceAdapter implements StockItemRepositoryPort {

    private final StockItemJpaRepository stockItems;

    @Override
    @Transactional
    public StockItem save(StockItem stockItem) {
        StockItemJpaEntity entity =
                stockItems.findById(stockItem.getSkuId()).orElseGet(StockItemJpaEntity::new);
        entity.setSkuId(stockItem.getSkuId());
        entity.setOnHand(stockItem.getOnHand());
        entity.setReserved(stockItem.getReserved());
        return toDomain(stockItems.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StockItem> findBySkuId(UUID skuId) {
        return stockItems.findById(skuId).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockItem> findBySkuIds(Collection<UUID> skuIds) {
        return stockItems.findAllById(skuIds).stream().map(this::toDomain).toList();
    }

    private StockItem toDomain(StockItemJpaEntity entity) {
        return StockItem.builder()
                .skuId(entity.getSkuId())
                .onHand(entity.getOnHand())
                .reserved(entity.getReserved())
                .build();
    }
}
