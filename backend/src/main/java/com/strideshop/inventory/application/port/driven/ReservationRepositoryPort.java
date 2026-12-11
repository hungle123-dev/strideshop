package com.strideshop.inventory.application.port.driven;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.inventory.domain.model.Reservation;

public interface ReservationRepositoryPort {

    /** Thêm mới hoặc ghi đè trạng thái; bị đổi đồng thời ở chỗ khác thì báo lỗi optimistic lock. */
    Reservation save(Reservation reservation);

    /** Mỗi đơn có tối đa một lượt giữ hàng ({@code uk_reservation_order}). */
    Optional<Reservation> findByOrderId(UUID orderId);
}
