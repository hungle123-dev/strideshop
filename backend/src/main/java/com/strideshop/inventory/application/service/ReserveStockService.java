package com.strideshop.inventory.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.dto.ReservationView;
import com.strideshop.inventory.application.dto.ReserveStockCommand;
import com.strideshop.inventory.application.port.driven.ReservationRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockItemRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.application.port.driving.ReserveStockUseCase;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.model.Reservation;
import com.strideshop.inventory.domain.model.ReservationLine;
import com.strideshop.inventory.domain.model.StockItem;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Giữ hàng cho cả đơn trong một transaction (ADR-0005, docs/05 §5).
 *
 * <ol>
 *   <li>Dựng {@link Reservation}: nó gộp dòng trùng SKU và sắp theo thứ tự khóa, nên hai đơn đồng
 *       thời không deadlock.
 *   <li>Mỗi dòng một câu UPDATE có điều kiện; điều kiện kiểm tra ngay trong câu lệnh nên READ
 *       COMMITTED là đủ.
 *   <li>Có dòng thiếu thì vẫn thử hết để báo đủ mọi dòng thiếu, rồi ném lỗi → rollback toàn bộ.
 *   <li>Đủ hết thì lưu lượt giữ (hạn {@link Reservation#DEFAULT_TTL}) cùng transaction.
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReserveStockService implements ReserveStockUseCase {

    private final StockReservationPort reservations;
    private final StockItemRepositoryPort stockItems;
    private final ReservationRepositoryPort reservationRepository;
    private final Clock clock;

    @Override
    @Transactional
    public ReservationView reserve(ReserveStockCommand command) {
        Reservation hold =
                Reservation.create(
                        command.orderId(),
                        command.lines().stream()
                                .map(line -> new ReservationLine(line.skuId(), line.quantity()))
                                .toList(),
                        Instant.now(clock),
                        Reservation.DEFAULT_TTL);
        List<StockShortageException.Shortage> shortages = new ArrayList<>();
        for (ReservationLine line : hold.getLines()) {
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
        Reservation saved = reservationRepository.save(hold);
        log.info("stock.reserved orderId={} lines={}", command.orderId(), hold.getLines().size());
        return new ReservationView(saved.getId(), saved.getExpiresAt());
    }
}
