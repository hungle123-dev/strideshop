package com.strideshop.inventory.application.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.error.DomainException;
import com.strideshop.inventory.application.dto.AdjustStockCommand;
import com.strideshop.inventory.application.dto.StockView;
import com.strideshop.inventory.application.port.driven.StockAdjustmentPort;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driving.AdjustStockUseCase;
import com.strideshop.inventory.domain.exception.StockItemNotFoundException;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.exception.StockShortageException.Shortage;
import com.strideshop.inventory.domain.model.StockAdjustment;
import com.strideshop.inventory.domain.model.StockItem;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Admin nhập hàng hoặc chỉnh kho (ADM-03, FR-ADM-02, M5 plan D-10). */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdjustStockService implements AdjustStockUseCase {

    private final StockAdjustmentPort stock;
    private final StockItemRepositoryPort stockItems;

    @Override
    @Transactional
    public StockView execute(AdjustStockCommand command) {
        StockAdjustment adjustment =
                StockAdjustment.of(
                        command.skuId(), command.reason(), command.delta(), command.note());
        StockItem item =
                stock.adjust(adjustment, command.adminId()).orElseThrow(() -> refused(adjustment));
        log.info(
                "inventory.stock.{} sku={} delta={} onHand={} by={}",
                adjustment.getReason(),
                item.getSkuId(),
                adjustment.getDelta(),
                item.getOnHand(),
                command.adminId());
        return StockView.of(item);
    }

    /**
     * Đọc lại chỉ để nói cho admin biết còn bao nhiêu. Quyết định từ chối đã xong ở câu UPDATE: số
     * đọc ở đây có thể đã khác vì khách vẫn đang mua.
     */
    private DomainException refused(StockAdjustment adjustment) {
        return stockItems
                .findBySkuId(adjustment.getSkuId())
                .<DomainException>map(
                        item ->
                                new StockShortageException(
                                        List.of(
                                                new Shortage(
                                                        item.getSkuId(),
                                                        -adjustment.getDelta(),
                                                        item.available()))))
                .orElseGet(() -> new StockItemNotFoundException(adjustment.getSkuId()));
    }
}
