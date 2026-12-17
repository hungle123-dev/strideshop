package com.strideshop.ordering.infrastructure.restapi;

import org.springframework.stereotype.Component;

import com.strideshop.common.web.idempotency.IdempotentResponseRecorder;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.port.driven.PlacedOrderReceiptPort;

import lombok.RequiredArgsConstructor;

/** Lưu response đặt đơn vào dòng {@code Idempotency-Key} của request đang chạy (TD-14). */
@Component
@RequiredArgsConstructor
public class PlacedOrderReceiptAdapter implements PlacedOrderReceiptPort {

    private final IdempotentResponseRecorder recorder;
    private final OrderAccessCookie accessCookie;

    @Override
    public void keep(PlacedOrderView order) {
        recorder.record(PlacedOrderReply.of(order, accessCookie));
    }
}
