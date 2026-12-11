package com.strideshop.inventory.application.port.driving;

import java.util.UUID;

/**
 * Hàng đang giữ của một đơn thành hàng đã bán: trừ cả {@code on_hand} và {@code reserved}
 * (ADR-0005). Đơn COD gọi ngay khi đặt (M3 plan D-12), đơn thẻ gọi khi webhook báo đã trả (ORD-06).
 */
public interface CommitReservationUseCase {

    /**
     * @throws com.strideshop.inventory.domain.exception.ReservationNotActiveException khi lượt giữ
     *     đã commit hoặc đã nhả
     * @throws IllegalStateException khi đơn không có lượt giữ hàng nào
     */
    void commit(UUID orderId);
}
