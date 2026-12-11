package com.strideshop.ordering.application.port.driven;

import java.util.Optional;

import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;

public interface OrderRepositoryPort {

    /** Thêm mới hoặc ghi đè; bị đổi đồng thời ở chỗ khác thì báo lỗi optimistic lock. */
    Order save(Order order);

    Optional<Order> findByNumber(OrderNumber number);
}
