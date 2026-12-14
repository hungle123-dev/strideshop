package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.MarkOrderPaidUseCase;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Đơn {@code PAID} và trừ kho (ORD-06; FR-CHK-07, BD-10). Chạy <b>trong</b> transaction của module
 * payment vừa ghi thanh toán thành công ({@code MANDATORY}): lỗi ở đây rollback cả thanh toán, cổng
 * gửi lại sự kiện.
 *
 * <p>Thanh toán chỉ nhận tiền khi đơn còn chờ: đóng đơn đóng luôn thanh toán trong cùng transaction
 * (ADR-0012). Gặp đơn không còn {@code PENDING_PAYMENT} là hai bên lệch nhau → ném lỗi, không đoán.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarkOrderPaidService implements MarkOrderPaidUseCase {

    private final OrderRepositoryPort orders;
    private final CommitReservationUseCase commitReservation;
    private final DomainEventPublisher events;
    private final Clock clock;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void markPaid(UUID orderId, String paymentRef) {
        Order order =
                orders.findById(orderId)
                        .orElseThrow(() -> new IllegalStateException("No order " + orderId));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new IllegalStateException(
                    "Order " + order.getNumber() + " is " + order.getStatus() + ", not waiting");
        }
        order.markPaid(paymentRef, Instant.now(clock));
        commitReservation.commit(order.getId());
        orders.save(order);
        // Event lấy từ `order` (đối tượng đã gọi markPaid): OrderPaidEvent → sau commit bỏ hàng đã
        // mua khỏi giỏ, gửi xác nhận.
        events.publishAll(order.pullDomainEvents());
        log.info("order.paid number={} ref={}", order.getNumber(), paymentRef);
    }
}
