package com.strideshop.inventory.application.port.driven;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Truy vấn lượt giữ hàng quá hạn, dùng index một phần {@code ix_reservation_active_expiry}. */
public interface OverdueHoldsPort {

    List<UUID> overdueOrderIds(Instant now, int limit);

    /**
     * Đặt {@code expiry_check_after} cho lượt giữ {@code ACTIVE} của đơn; {@code false} nếu không
     * có.
     */
    boolean defer(UUID orderId, Instant until);
}
