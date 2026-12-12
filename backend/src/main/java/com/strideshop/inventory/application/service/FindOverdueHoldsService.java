package com.strideshop.inventory.application.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.inventory.application.port.driven.OverdueHoldsPort;
import com.strideshop.inventory.application.port.driving.FindOverdueHoldsUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FindOverdueHoldsService implements FindOverdueHoldsUseCase {

    private final OverdueHoldsPort overdueHolds;

    @Override
    public List<UUID> overdueOrderIds(Instant now, int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive: " + limit);
        }
        return overdueHolds.overdueOrderIds(now, limit);
    }
}
