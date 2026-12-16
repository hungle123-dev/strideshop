package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;

import lombok.RequiredArgsConstructor;

/**
 * Nơi duy nhất quyết định ai mở được đơn nào, dùng chung cho xem đơn và trả thẻ.
 *
 * <ul>
 *   <li>Đơn của tài khoản: chỉ chính tài khoản đó (ORD-08).
 *   <li>Đơn guest: token trong cookie {@code order_access}, trong {@link Order#GUEST_ACCESS_WINDOW}
 *       (M3 plan D-10).
 *   <li>Staff mở được mọi đơn ({@link #openForStaff}); ai là staff thì {@code SecurityConfig} kiểm.
 * </ul>
 *
 * Mã sai định dạng, không có đơn, đơn của người khác, sai token hay quá hạn đều là cùng một 404:
 * người ngoài không phân biệt được mã đơn có thật hay không.
 */
@Component
@RequiredArgsConstructor
class OrderAccess {

    private final OrderRepositoryPort orders;
    private final Clock clock;

    Order open(String orderNumber, OrderViewer viewer) {
        return parse(orderNumber)
                .flatMap(orders::findByNumber)
                .filter(order -> mayOpen(order, viewer))
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));
    }

    /** Chỉ gọi từ use case nằm sau {@code /api/v1/admin/orders/**}. */
    Order openForStaff(String orderNumber) {
        return parse(orderNumber)
                .flatMap(orders::findByNumber)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));
    }

    private boolean mayOpen(Order order, OrderViewer viewer) {
        if (order.isPlacedBy(viewer.customerId())) {
            return true;
        }
        String token = viewer.guestToken();
        return token != null && order.isViewableWith(SecretTokens.hash(token), Instant.now(clock));
    }

    private static Optional<OrderNumber> parse(String raw) {
        try {
            return Optional.of(OrderNumber.parse(raw));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
