package com.strideshop.inventory.application.port.driving;

import com.strideshop.inventory.application.dto.ReservationView;
import com.strideshop.inventory.application.dto.ReserveStockCommand;

public interface ReserveStockUseCase {

    /**
     * Giữ hàng cho mọi dòng hoặc không dòng nào (FR-CHK-03), trong {@link
     * com.strideshop.inventory.domain.model.Reservation#DEFAULT_TTL} (FR-CHK-02). Lưu lại lượt giữ
     * để job hết hạn nhả (ORD-07) hoặc thanh toán commit.
     *
     * @throws com.strideshop.inventory.domain.exception.StockShortageException khi có dòng thiếu
     *     hàng, liệt kê đủ mọi dòng thiếu
     */
    ReservationView reserve(ReserveStockCommand command);
}
