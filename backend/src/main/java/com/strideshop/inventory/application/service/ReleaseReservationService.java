package com.strideshop.inventory.application.service;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.ReservationRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.application.port.driving.ReleaseReservationUseCase;
import com.strideshop.inventory.domain.model.Reservation;
import com.strideshop.inventory.domain.model.ReservationLine;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Nhả lượt giữ hàng của một đơn, đối xứng với {@link CommitReservationService}: đổi trạng thái ở
 * domain trước ({@code requireActive} chặn nhả hai lần), rồi mỗi dòng một câu UPDATE có điều kiện.
 * Một dòng không nhả được nghĩa là bất biến đã hỏng: ném lỗi để rollback cả transaction.
 *
 * <p>Hai lần nhả chồng nhau cho cùng đơn: lần sau thấy {@code RELEASED} và dừng ở {@code
 * requireActive}; nếu cả hai cùng đọc được {@code ACTIVE}, cột {@code version} làm lần lưu sau lỗi
 * optimistic lock và rollback, kể cả các câu UPDATE tồn kho của nó.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReleaseReservationService implements ReleaseReservationUseCase {

    private final ReservationRepositoryPort reservationRepository;
    private final StockReservationPort stock;

    @Override
    @Transactional
    public void release(UUID orderId) {
        Reservation reservation =
                reservationRepository
                        .findByOrderId(orderId)
                        .orElseThrow(
                                () -> new IllegalStateException("No reservation for " + orderId));
        reservation.release();
        // Cùng thứ tự SKU như lúc giữ (StockReserver): hai transaction khóa dòng tồn kho theo cùng
        // một thứ tự thì không deadlock nhau.
        List<ReservationLine> lines =
                reservation.getLines().stream()
                        .sorted(Comparator.comparing(line -> line.skuId().toString()))
                        .toList();
        for (ReservationLine line : lines) {
            if (!stock.release(line.skuId(), line.quantity(), orderId)) {
                throw new IllegalStateException(
                        "SKU " + line.skuId() + " does not hold " + line.quantity() + " units");
            }
        }
        reservationRepository.save(reservation);
        log.info("stock.released orderId={} lines={}", orderId, reservation.getLines().size());
    }
}
