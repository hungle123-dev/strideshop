package com.strideshop.ordering.infrastructure.event;

import org.springframework.stereotype.Component;

import com.strideshop.cart.application.port.driving.RemovePurchasedItemsUseCase;
import com.strideshop.common.messaging.outbox.EventConsumer;
import com.strideshop.common.messaging.outbox.EventSubscriptions;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;

import lombok.RequiredArgsConstructor;

/**
 * Bỏ hàng đã mua khỏi giỏ khi đơn đã chắc chắn: COD vừa đặt, thẻ vừa trả (D-6). Nằm ở {@code
 * ordering} chứ không ở {@code cart}: {@code ordering} đã gọi {@code cart.application}, {@code
 * cart} nghe ngược event của {@code ordering} thì hai module phụ thuộc vòng.
 *
 * <p>Giỏ đang bị sửa ở tab khác (409) thì outbox gọi lại sau vài giây.
 */
@Component
@RequiredArgsConstructor
public class PurchasedItemsConsumer implements EventConsumer {

    private final RemovePurchasedItemsUseCase purchasedItems;

    @Override
    public String name() {
        return "cart-cleanup";
    }

    @Override
    public void subscribe(EventSubscriptions on) {
        on.event(OrderPlacedEvent.class, this::onPlaced);
        on.event(OrderPaidEvent.class, this::onPaid);
    }

    void onPlaced(OrderPlacedEvent event) {
        if (event.isCashOnDelivery()) {
            purchasedItems.remove(event.cartId(), event.quantities());
        }
    }

    void onPaid(OrderPaidEvent event) {
        purchasedItems.remove(event.cartId(), event.quantities());
    }
}
