package com.strideshop.ordering.application.port.driven;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;

public interface OrderRepositoryPort {

    /** Thêm mới hoặc ghi đè; bị đổi đồng thời ở chỗ khác thì báo lỗi optimistic lock. */
    Order save(Order order);

    Optional<Order> findByNumber(OrderNumber number);

    Optional<Order> findById(UUID id);

    /** Đơn thẻ còn chờ trả tiền của giỏ {@code cartId} (BD-09); thường không quá một. */
    List<Order> findPendingByCartId(UUID cartId);
}
