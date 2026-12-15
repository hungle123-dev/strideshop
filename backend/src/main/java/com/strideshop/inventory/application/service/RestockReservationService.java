package com.strideshop.inventory.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.inventory.application.port.driven.ReservationRepositoryPort;
import com.strideshop.inventory.application.port.driven.StockReservationPort;
import com.strideshop.inventory.application.port.driving.RestockReservationUseCase;
import com.strideshop.inventory.domain.model.Reservation;
import com.strideshop.inventory.domain.model.ReservationLine;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Nhập lại kho hàng của một đơn đã bán (M4 plan D-9), cùng khuôn với {@link
 * CommitReservationService}: đổi trạng thái ở domain trước ({@code COMMITTED → RETURNED} chặn nhập
 * hai lần), rồi mỗi dòng một câu UPDATE theo thứ tự SKU của {@link Reservation#getLines()}, như mọi
 * thao tác kho khác nên không deadlock với chúng.
 *
 * <p>{@code MANDATORY}: chỉ chạy trong transaction huỷ đơn. Hai lần huỷ chồng nhau cùng đọc được
 * {@code COMMITTED} thì cột {@code version} của lượt giữ làm lần lưu sau lỗi, rollback cả các câu
 * UPDATE tồn kho của nó.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RestockReservationService implements RestockReservationUseCase {

    private final ReservationRepositoryPort reservationRepository;
    private final StockReservationPort stock;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void restock(UUID orderId) {
        Reservation reservation =
                reservationRepository
                        .findByOrderId(orderId)
                        .orElseThrow(
                                () -> new IllegalStateException("No reservation for " + orderId));
        reservation.returnToStock();
        for (ReservationLine line : reservation.getLines()) {
            if (!stock.restock(line.skuId(), line.quantity(), orderId)) {
                throw new IllegalStateException("SKU " + line.skuId() + " has no stock item");
            }
        }
        reservationRepository.save(reservation);
        log.info("stock.restocked orderId={} lines={}", orderId, reservation.getLines().size());
    }
}
