package com.strideshop.inventory.application.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.dto.StockCheckView;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driving.CheckStockUseCase;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.exception.StockShortageException.Shortage;
import com.strideshop.inventory.domain.model.StockCoverage;
import com.strideshop.inventory.domain.model.StockItem;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CheckStockService implements CheckStockUseCase {

    private final StockItemRepositoryPort stockItems;

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, StockCheckView> coverageOf(Map<UUID, Integer> quantities) {
        if (quantities.isEmpty()) {
            return Map.of();
        }
        Map<UUID, StockItem> stock =
                stockItems.findBySkuIds(quantities.keySet()).stream()
                        .collect(Collectors.toMap(StockItem::getSkuId, Function.identity()));
        Map<UUID, StockCheckView> coverage = new LinkedHashMap<>();
        quantities.forEach(
                (skuId, quantity) -> {
                    StockItem item = stock.get(skuId);
                    StockCoverage c = item == null ? StockCoverage.OUT : item.coverage(quantity);
                    int orderable = item == null ? 0 : item.available();
                    coverage.put(
                            skuId,
                            new StockCheckView(
                                    StockCheckView.Coverage.valueOf(c.name()), orderable));
                });
        return coverage;
    }

    /**
     * Báo giá checkout (REV-08): thiếu hàng thì dừng ngay ở bước đầu, cùng lỗi với lúc đặt đơn, chứ
     * không để khách điền xong địa chỉ, cách giao rồi mới biết. Không khóa gì: đặt đơn vẫn giữ hàng
     * thật và kiểm lại.
     */
    @Override
    @Transactional(readOnly = true)
    public void requireOrderable(Map<UUID, Integer> quantities) {
        List<Shortage> shortages = new ArrayList<>();
        coverageOf(quantities)
                .forEach(
                        (skuId, view) -> {
                            if (view.coverage() != StockCheckView.Coverage.IN_STOCK) {
                                shortages.add(
                                        new Shortage(
                                                skuId, quantities.get(skuId), view.orderable()));
                            }
                        });
        if (!shortages.isEmpty()) {
            throw new StockShortageException(shortages);
        }
    }
}
