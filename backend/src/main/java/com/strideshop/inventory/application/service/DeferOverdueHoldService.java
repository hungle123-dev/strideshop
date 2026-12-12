package com.strideshop.inventory.application.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.inventory.application.port.driven.OverdueHoldsPort;
import com.strideshop.inventory.application.port.driving.DeferOverdueHoldUseCase;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DeferOverdueHoldService implements DeferOverdueHoldUseCase {

    private final OverdueHoldsPort overdueHolds;

    @Override
    public boolean defer(UUID orderId, Instant until) {
        return overdueHolds.defer(orderId, until);
    }
}
