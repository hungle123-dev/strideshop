package com.strideshop.inventory.application.dto;

import java.util.UUID;

import com.strideshop.inventory.domain.model.StockAdjustmentReason;

public record AdjustStockCommand(
        UUID adminId, UUID skuId, StockAdjustmentReason reason, int delta, String note) {}
