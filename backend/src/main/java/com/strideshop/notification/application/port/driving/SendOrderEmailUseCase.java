package com.strideshop.notification.application.port.driving;

import java.util.UUID;

/**
 * Báo cho khách khi đơn đổi trạng thái (NOTI-01; FR-CHK-07, FR-ORD-08). Gọi từ bên nhận sự kiện,
 * sau commit, ít nhất một lần.
 *
 * @throws RuntimeException khi gửi không được: sự kiện quay lại sau, như mọi bên nhận lỗi
 */
public interface SendOrderEmailUseCase {

    /** COD vừa đặt, hoặc thẻ vừa trả (BD-13). */
    void confirmed(UUID orderId);

    void shipped(UUID orderId, String trackingNo);

    void delivered(UUID orderId);

    /**
     * @param refundOwed đơn đã thu tiền qua cổng nên tiền sẽ được hoàn
     */
    void cancelled(UUID orderId, boolean refundOwed);
}
