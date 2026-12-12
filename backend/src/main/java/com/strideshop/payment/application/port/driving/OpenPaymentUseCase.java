package com.strideshop.payment.application.port.driving;

import com.strideshop.payment.application.dto.OpenPaymentCommand;

/** Mở thanh toán cho đơn trả trực tuyến; ordering gọi trong transaction đặt đơn (ADR-0012). */
public interface OpenPaymentUseCase {

    void open(OpenPaymentCommand command);
}
