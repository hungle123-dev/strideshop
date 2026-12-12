package com.strideshop.ordering.application.port.driven;

import com.strideshop.ordering.domain.model.Order;

/**
 * Báo cho khách về đơn (FR-CHK-07, BD-13). M3 chỉ ghi nội dung ra log (M3 plan D-8); SMTP thật ở
 * M6.
 */
public interface OrderNotificationPort {

    /** Xác nhận đơn: COD ngay khi đặt, thẻ khi đã trả tiền. */
    void sendOrderConfirmation(Order order);
}
