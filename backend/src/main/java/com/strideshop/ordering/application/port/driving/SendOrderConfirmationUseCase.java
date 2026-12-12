package com.strideshop.ordering.application.port.driving;

import java.util.UUID;

/** Gửi xác nhận đơn cho khách (FR-CHK-07, BD-13): COD khi đặt, thẻ khi đã trả. */
public interface SendOrderConfirmationUseCase {

    void send(UUID orderId);
}
