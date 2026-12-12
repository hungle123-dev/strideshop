package com.strideshop.ordering.application.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.port.driven.OrderNotificationPort;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.SendOrderConfirmationUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Đọc đơn đã commit rồi giao cho {@link OrderNotificationPort} (M3: ghi log, D-8). */
@Slf4j
@Service
@RequiredArgsConstructor
public class SendOrderConfirmationService implements SendOrderConfirmationUseCase {

    private final OrderRepositoryPort orders;
    private final OrderNotificationPort notifications;

    @Override
    @Transactional(readOnly = true)
    public void send(UUID orderId) {
        orders.findById(orderId)
                .ifPresentOrElse(
                        notifications::sendOrderConfirmation,
                        () -> log.warn("order.confirmation.skipped orderId={} missing", orderId));
    }
}
