package com.strideshop.inventory.application.port.driving;

import java.util.UUID;

/**
 * Nhả hàng đang giữ của một đơn: hàng lại bán được cho người khác ({@code reserved} giảm,
 * ADR-0005). Gọi khi đơn thẻ hết hạn hoặc bị đơn mới của cùng giỏ thay (ORD-07; FR-CHK-04, BD-09).
 */
public interface ReleaseReservationUseCase {

    /**
     * Chạy trong transaction của bên gọi nếu có: nhả hàng phải thành công cùng việc đổi trạng thái
     * đơn.
     *
     * @throws com.strideshop.inventory.domain.exception.ReservationNotActiveException khi lượt giữ
     *     đã commit hoặc đã nhả (hai lần chạy chồng nhau: lần sau dừng ở đây)
     * @throws IllegalStateException khi đơn không có lượt giữ hàng nào
     */
    void release(UUID orderId);
}
