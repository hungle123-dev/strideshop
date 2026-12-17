package com.strideshop.ordering.infrastructure.event;

import org.springframework.stereotype.Component;

import com.strideshop.common.messaging.outbox.EventConsumer;
import com.strideshop.common.messaging.outbox.EventSubscriptions;
import com.strideshop.ordering.application.port.driving.SendOrderConfirmationUseCase;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Gửi xác nhận khi đơn đã chắc chắn: COD vừa đặt, thẻ vừa trả (BD-13). Tách khỏi {@link
 * PurchasedItemsConsumer} để dọn giỏ lỗi thì khách vẫn được báo (TD-16).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderConfirmationConsumer implements EventConsumer {

    private final SendOrderConfirmationUseCase sendConfirmation;

    @Override
    public String name() {
        return "order-confirmation";
    }

    @Override
    public void subscribe(EventSubscriptions on) {
        on.event(OrderPlacedEvent.class, this::onPlaced);
        on.event(OrderPaidEvent.class, this::onPaid);
    }

    void onPlaced(OrderPlacedEvent event) {
        if (event.isCashOnDelivery()) {
            log.info("order.confirmed number={} via=COD", event.orderNumber());
            sendConfirmation.send(event.orderId());
        }
    }

    void onPaid(OrderPaidEvent event) {
        sendConfirmation.send(event.orderId());
    }
}
