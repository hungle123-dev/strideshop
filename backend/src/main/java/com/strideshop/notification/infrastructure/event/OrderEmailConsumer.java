package com.strideshop.notification.infrastructure.event;

import org.springframework.stereotype.Component;

import com.strideshop.common.messaging.outbox.EventConsumer;
import com.strideshop.common.messaging.outbox.EventSubscriptions;
import com.strideshop.notification.application.port.driving.SendOrderEmailUseCase;
import com.strideshop.ordering.domain.event.OrderCancelledEvent;
import com.strideshop.ordering.domain.event.OrderDeliveredEvent;
import com.strideshop.ordering.domain.event.OrderPaidEvent;
import com.strideshop.ordering.domain.event.OrderPlacedEvent;
import com.strideshop.ordering.domain.event.OrderShippedEvent;

import lombok.RequiredArgsConstructor;

/**
 * Email cho khách khi đơn đổi trạng thái (NOTI-01). Thay bên nhận {@code order-confirmation} của
 * {@code ordering} (chỉ ghi log, M3 plan D-8). Chuyện gì xảy ra lấy từ chính sự kiện (M6 plan D-5):
 * tin gửi lại sau 30 phút cho đơn đã đổi trạng thái vẫn nói đúng chuyện của lúc đó.
 */
@Component
@RequiredArgsConstructor
public class OrderEmailConsumer implements EventConsumer {

    private final SendOrderEmailUseCase email;

    @Override
    public String name() {
        return "order-email";
    }

    /** Gửi SMTP: ngoài transaction, không giữ kết nối DB trong lúc chờ máy chủ mail. */
    @Override
    public boolean worksOutsideDatabase() {
        return true;
    }

    @Override
    public void subscribe(EventSubscriptions on) {
        on.event(OrderPlacedEvent.class, this::onPlaced);
        on.event(OrderPaidEvent.class, this::onPaid);
        on.event(OrderShippedEvent.class, this::onShipped);
        on.event(OrderDeliveredEvent.class, this::onDelivered);
        on.event(OrderCancelledEvent.class, this::onCancelled);
    }

    /** Đơn thẻ chưa chắc khách trả: xác nhận khi đã trả ({@link #onPaid}, BD-13). */
    void onPlaced(OrderPlacedEvent event) {
        if (event.isCashOnDelivery()) {
            email.confirmed(event.orderId());
        }
    }

    void onPaid(OrderPaidEvent event) {
        email.confirmed(event.orderId());
    }

    void onShipped(OrderShippedEvent event) {
        email.shipped(event.orderId(), event.trackingNo());
    }

    void onDelivered(OrderDeliveredEvent event) {
        email.delivered(event.orderId());
    }

    /**
     * Đơn thẻ bỏ trước khi trả chưa từng được xác nhận, và chính khách vừa bấm bỏ: không có gì để
     * báo. Còn lại (COD, đơn đã trả) khách đã nhận email xác nhận nên phải biết đơn không còn.
     */
    void onCancelled(OrderCancelledEvent event) {
        if (event.wasSold()) {
            email.cancelled(event.orderId(), event.refundRequired());
        }
    }
}
