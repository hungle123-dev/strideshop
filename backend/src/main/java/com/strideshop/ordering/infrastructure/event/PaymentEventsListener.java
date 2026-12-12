package com.strideshop.ordering.infrastructure.event;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.strideshop.ordering.application.port.driving.MarkOrderPaidUseCase;
import com.strideshop.payment.domain.event.PaymentSucceededEvent;

import lombok.RequiredArgsConstructor;

/**
 * Nghe module payment (ADR-0012). <b>Đồng bộ</b>, cùng transaction với lần ghi thanh toán
 * ({@code @EventListener}, không {@code AFTER_COMMIT}): đơn {@code PAID} và trừ kho phải commit
 * cùng thanh toán, lỗi thì cả hai rollback (docs/03 §1.4, luật 3).
 */
@Component
@RequiredArgsConstructor
public class PaymentEventsListener {

    private final MarkOrderPaidUseCase markOrderPaid;

    @EventListener
    public void onSucceeded(PaymentSucceededEvent event) {
        markOrderPaid.markPaid(event.orderId(), event.providerRef());
    }
}
