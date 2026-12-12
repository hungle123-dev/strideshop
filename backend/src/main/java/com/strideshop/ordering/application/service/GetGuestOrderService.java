package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.GetGuestOrderUseCase;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;

import lombok.RequiredArgsConstructor;

/**
 * Trang xác nhận đơn của guest (M3 plan D-10). Mã sai định dạng, không có đơn, thiếu/sai token hay
 * quá {@link Order#GUEST_ACCESS_WINDOW} đều là cùng một 404: người ngoài không phân biệt được mã
 * đơn có thật hay không.
 */
@Service
@RequiredArgsConstructor
public class GetGuestOrderService implements GetGuestOrderUseCase {

    private final OrderRepositoryPort orders;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public OrderDetailView get(String orderNumber, String accessToken) {
        Instant now = Instant.now(clock);
        return parse(orderNumber)
                .filter(number -> accessToken != null && !accessToken.isBlank())
                .flatMap(orders::findByNumber)
                .filter(order -> order.isViewableWith(OrderAccessTokens.hash(accessToken), now))
                .map(OrderDetailView::from)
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
