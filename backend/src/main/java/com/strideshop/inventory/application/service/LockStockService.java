package com.strideshop.inventory.application.service;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.application.port.driving.LockStockUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class LockStockService implements LockStockUseCase {

    private final StockReservationPort stock;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lock(Collection<UUID> skuIds) {
        List<UUID> distinct = skuIds.stream().distinct().toList();
        if (!distinct.isEmpty()) {
            stock.lock(distinct);
        }
    }
}
