package com.strideshop.ordering.infrastructure.event;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.strideshop.catalog.application.port.driving.RecordSalesUseCase;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;

import lombok.RequiredArgsConstructor;

/**
 * Đếm số đã bán cho cách sắp "bán chạy" (REV-06): cộng khi đơn đã chắc chắn (COD vừa đặt, thẻ vừa
 * trả), trừ lại khi đơn đã bán bị huỷ. Chạy sau commit, trên thread khác, như {@link
 * OrderEventsListener}. Tách khỏi listener đó để sửa giỏ lỗi thì số bán vẫn được đếm.
 *
 * <p>App chết ngay sau commit thì mất một lượt đếm, tới khi có outbox (M6). Chấp nhận được: số này
 * chỉ để xếp hạng, không dùng để đối soát.
 */
@Component
@RequiredArgsConstructor
public class SalesCountListener {

    private final RecordSalesUseCase sales;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPlaced(OrderPlacedEvent event) {
        if (event.isCashOnDelivery()) {
            sales.sold(event.quantities());
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaid(OrderPaidEvent event) {
        sales.sold(event.quantities());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCancelled(OrderCancelledEvent event) {
        if (event.wasSold()) {
            sales.unsold(event.quantities());
        }
    }
}
