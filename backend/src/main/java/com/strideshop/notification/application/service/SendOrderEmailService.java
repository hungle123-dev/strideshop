package com.strideshop.notification.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.notification.application.dto.OrderEmail;
import com.strideshop.notification.application.dto.OrderUpdate;
import com.strideshop.notification.application.port.driven.OrderMailPort;
import com.strideshop.notification.application.port.driving.SendOrderEmailUseCase;
import com.strideshop.ordering.application.port.driving.GetOrderForEmailUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Không mở transaction: đọc đơn trong transaction ngắn của {@code ordering}, rồi mới gọi máy chủ
 * mail. SMTP chậm thì không giữ kết nối DB nào (REV-07, A-2).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SendOrderEmailService implements SendOrderEmailUseCase {

    private final GetOrderForEmailUseCase orders;
    private final OrderMailPort mail;

    @Override
    public void confirmed(UUID orderId) {
        send(orderId, OrderUpdate.CONFIRMED, null, false);
    }

    @Override
    public void shipped(UUID orderId, String trackingNo) {
        send(orderId, OrderUpdate.SHIPPED, trackingNo, false);
    }

    @Override
    public void delivered(UUID orderId) {
        send(orderId, OrderUpdate.DELIVERED, null, false);
    }

    @Override
    public void cancelled(UUID orderId, boolean refundOwed) {
        send(orderId, OrderUpdate.CANCELLED, null, refundOwed);
    }

    private void send(UUID orderId, OrderUpdate update, String trackingNo, boolean refundOwed) {
        orders.get(orderId)
                .ifPresentOrElse(
                        order -> {
                            mail.send(new OrderEmail(update, order, trackingNo, refundOwed));
                            log.info(
                                    "order.email.sent number={} update={}",
                                    order.orderNumber(),
                                    update);
                        },
                        () ->
                                log.warn(
                                        "order.email.skipped orderId={} update={}: no such order",
                                        orderId,
                                        update));
    }
}
