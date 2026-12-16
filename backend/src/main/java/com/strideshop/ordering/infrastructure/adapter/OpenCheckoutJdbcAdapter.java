package com.strideshop.ordering.infrastructure.adapter;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.cart.application.port.driven.OpenCheckoutPort;

import lombok.RequiredArgsConstructor;

/**
 * Trả lời cho {@code cart} giỏ nào đang có đơn thẻ chờ trả (BD-09, CART-06). Đọc bảng của chính
 * {@code ordering}; dùng index {@code uk_orders_pending_cart} (cart_id, chỉ đơn chờ trả).
 */
@Component
@RequiredArgsConstructor
public class OpenCheckoutJdbcAdapter implements OpenCheckoutPort {

    private final JdbcClient jdbc;

    @Override
    public Set<UUID> cartsWithOpenCheckout(Collection<UUID> cartIds) {
        if (cartIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(
                jdbc.sql(
                                """
                                SELECT cart_id FROM ordering.orders
                                WHERE cart_id IN (:ids) AND status = 'PENDING_PAYMENT'
                                """)
                        .param("ids", cartIds)
                        .query(UUID.class)
                        .list());
    }
}
