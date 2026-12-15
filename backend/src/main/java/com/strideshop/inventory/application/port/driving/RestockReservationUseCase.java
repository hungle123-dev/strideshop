package com.strideshop.inventory.application.port.driving;

import java.util.UUID;

/**
 * Hàng của một đơn đã bán về lại kho khi đơn bị huỷ (ORD-09; FR-ORD-06, M4 plan D-9): {@code
 * on_hand} tăng, hàng bán lại được.
 */
public interface RestockReservationUseCase {

    /**
     * Bắt buộc chạy trong transaction huỷ đơn của bên gọi: kho chỉ được cộng nếu đơn thật sự huỷ.
     *
     * @throws com.strideshop.inventory.domain.exception.ReservationNotCommittedException khi hàng
     *     chưa bán hoặc đã nhập lại rồi (hai lần huỷ chồng nhau: lần sau dừng ở đây)
     * @throws IllegalStateException khi đơn không có lượt giữ hàng nào
     */
    void restock(UUID orderId);
}
