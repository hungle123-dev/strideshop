package com.strideshop.inventory.application.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.application.port.driving.ReserveStockUseCase;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.model.ReservationLine;
import com.strideshop.inventory.domain.model.StockItem;
import com.strideshop.inventory.domain.service.StockReserver;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Giữ hàng cho cả đơn trong một transaction (ADR-0005, docs/05 §5).
 *
 * <ol>
 *   <li>Gộp dòng trùng SKU, sắp SKU tăng dần: hai đơn đồng thời luôn khoá dòng theo cùng thứ tự nên
 *       không deadlock.
 *   <li>Mỗi dòng một câu UPDATE có điều kiện; điều kiện kiểm tra ngay trong câu lệnh nên READ
 *       COMMITTED là đủ.
 *   <li>Có dòng thiếu thì vẫn thử hết để báo đủ mọi dòng thiếu, rồi ném lỗi → rollback toàn bộ.
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReserveStockService implements ReserveStockUseCase {

    private final StockReservationPort reservations;
    private final StockItemRepositoryPort stockItems;

    @Override
    @Transactional
    public void reserve(ReserveStockCommand command) {
        Preconditions.requireNonNull(command.orderId(), "orderId");
        Preconditions.requireNonNull(command.lines(), "lines");
        if (command.lines().isEmpty()) {
            throw new IllegalArgumentException("Nothing to reserve");
        }
        List<StockShortageException.Shortage> shortages = new ArrayList<>();
        List<ReservationLine> lines =
                command.lines().stream()
                        .map(line -> new ReservationLine(line.skuId(), line.quantity()))
                        .toList();
        for (ReservationLine line : StockReserver.mergeAndSort(lines)) {
            if (!reservations.tryReserve(line.skuId(), line.quantity(), command.orderId())) {
                int available =
                        stockItems.findBySkuId(line.skuId()).map(StockItem::available).orElse(0);
                shortages.add(
                        new StockShortageException.Shortage(
                                line.skuId(), line.quantity(), available));
            }
        }
        if (!shortages.isEmpty()) {
            log.info("stock.reserve.short orderId={} shortages={}", command.orderId(), shortages);
            throw new StockShortageException(shortages);
        }
        log.info("stock.reserved orderId={} lines={}", command.orderId(), command.lines().size());
    }
}
