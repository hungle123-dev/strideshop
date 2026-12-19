package com.strideshop.notification.application.port.driven;

import com.strideshop.notification.application.dto.OrderEmail;

/** Dựng và gửi email đơn hàng. Gửi không được thì ném lỗi, không nuốt. */
public interface OrderMailPort {

    void send(OrderEmail email);
}
