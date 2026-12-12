package com.strideshop.inventory.application.service;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.ReservationRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.inventory.domain.model.Reservation;
import com.strideshop.inventory.domain.model.ReservationLine;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Commit lượt giữ hàng của một đơn (ADR-0005): đổi trạng thái ở domain trước ({@code requireActive}
 * chặn commit hai lần), rồi mỗi dòng một câu UPDATE có điều kiện theo thứ tự SKU đã sắp lúc giữ
 * (không deadlock). Một dòng không trừ được nghĩa là bất biến đã hỏng: ném lỗi để rollback cả
 * transaction thay vì commit nửa vời.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommitReservationService implements CommitReservationUseCase {

    private final ReservationRepositoryPort reservationRepository;
    private final StockReservationPort stock;

    @Override
    @Transactional
    public void commit(UUID orderId) {
        Reservation reservation =
                reservationRepository
                        .findByOrderId(orderId)
                        .orElseThrow(
                                () -> new IllegalStateException("No reservation for " + orderId));
        reservation.commit();
        // Cùng thứ tự SKU như lúc giữ (StockReserver): thứ tự đọc từ DB không được bảo đảm, mà
        // hai transaction khóa dòng tồn kho khác thứ tự thì có thể deadlock nhau.
        List<ReservationLine> lines =
                reservation.getLines().stream()
                        .sorted(Comparator.comparing(line -> line.skuId().toString()))
                        .toList();
        for (ReservationLine line : lines) {
            if (!stock.commit(line.skuId(), line.quantity(), orderId)) {
                throw new IllegalStateException(
                        "SKU " + line.skuId() + " does not hold " + line.quantity() + " units");
            }
        }
        reservationRepository.save(reservation);
        log.info("stock.committed orderId={} lines={}", orderId, reservation.getLines().size());
    }
}
