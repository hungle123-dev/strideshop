package com.strideshop.ordering.application.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.model.Order;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Đưa đơn tới bước tiếp theo của việc giao hàng (ORD-10): {@code PROCESSING}, {@code SHIPPED},
 * {@code DELIVERED}. Không đụng kho hay tiền, nên chỉ một lần ghi đơn.
 *
 * <p>Đọc lại đơn <b>trong</b> transaction, như {@link OrderCanceller}: hai staff bấm cùng lúc thì
 * cả hai đọc cùng {@code version}, bên ghi sau chờ khóa dòng rồi lỗi optimistic lock (409).
 */
@Slf4j
@Component
@RequiredArgsConstructor
class OrderAdvancer {

    private final OrderRepositoryPort orders;
    private final DomainEventPublisher events;

    @Transactional
    public void advance(UUID orderId, TransitionOrderCommand command, Instant now) {
        Order order =
                orders.findById(orderId)
                        .orElseThrow(() -> new IllegalStateException("No order " + orderId));
        command.requireStillAt(order.getStatus());
        UUID staff = command.staffId();
        switch (command.to()) {
            case PROCESSING -> order.startProcessing(staff, now);
            case SHIPPED -> order.ship(command.trackingNo(), staff, now);
            case DELIVERED -> order.deliver(staff, now);
            case CANCELLED ->
                    throw new IllegalArgumentException("Cancelling goes through OrderCanceller");
        }
        orders.save(order);
        events.publishAll(order.pullDomainEvents());
        log.info("order.advanced number={} status={}", order.getNumber(), order.getStatus());
    }
}
