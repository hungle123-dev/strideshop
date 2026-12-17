package com.strideshop.ordering.infrastructure.event;

import org.springframework.stereotype.Component;

import com.strideshop.catalog.application.port.driving.RecordSalesUseCase;
import com.strideshop.common.messaging.outbox.EventConsumer;
import com.strideshop.common.messaging.outbox.EventSubscriptions;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;

import lombok.RequiredArgsConstructor;

/**
 * Đếm số đã bán cho cách sắp "bán chạy" (REV-06): cộng khi đơn đã chắc chắn (COD vừa đặt, thẻ vừa
 * trả), trừ lại khi đơn đã bán bị huỷ. Qua outbox nên mỗi đơn được đếm đúng một lần.
 */
@Component
@RequiredArgsConstructor
public class SalesCountConsumer implements EventConsumer {

    private final RecordSalesUseCase sales;

    @Override
    public String name() {
        return "sales-count";
    }

    @Override
    public void subscribe(EventSubscriptions on) {
        on.event(OrderPlacedEvent.class, this::onPlaced);
        on.event(OrderPaidEvent.class, this::onPaid);
        on.event(OrderCancelledEvent.class, this::onCancelled);
    }

    void onPlaced(OrderPlacedEvent event) {
        if (event.isCashOnDelivery()) {
            sales.sold(event.quantities());
        }
    }

    void onPaid(OrderPaidEvent event) {
        sales.sold(event.quantities());
    }

    void onCancelled(OrderCancelledEvent event) {
        if (event.wasSold()) {
            sales.unsold(event.quantities());
        }
    }
}
