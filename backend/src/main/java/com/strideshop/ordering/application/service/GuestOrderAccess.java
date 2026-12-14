package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.strideshop.common.domain.util.SecretTokens;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;

import lombok.RequiredArgsConstructor;

/**
 * Mở đơn của guest bằng token trong cookie {@code order_access} (M3 plan D-10), dùng chung cho xem
 * đơn và xin thanh toán thẻ. Mã sai định dạng, không có đơn, thiếu/sai token hay quá {@link
 * Order#GUEST_ACCESS_WINDOW} đều là cùng một 404: người ngoài không phân biệt được mã đơn có thật
 * hay không.
 */
@Component
@RequiredArgsConstructor
class GuestOrderAccess {

    private final OrderRepositoryPort orders;
    private final Clock clock;

    Order open(String orderNumber, String accessToken) {
        Instant now = Instant.now(clock);
        return parse(orderNumber)
                .filter(number -> accessToken != null && !accessToken.isBlank())
                .flatMap(orders::findByNumber)
                .filter(order -> order.isViewableWith(SecretTokens.hash(accessToken), now))
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));
    }

    private static Optional<OrderNumber> parse(String raw) {
        try {
            return Optional.of(OrderNumber.parse(raw));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
