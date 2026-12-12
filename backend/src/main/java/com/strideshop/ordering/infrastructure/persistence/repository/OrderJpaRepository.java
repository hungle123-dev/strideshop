package com.strideshop.ordering.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.strideshop.ordering.infrastructure.persistence.entity.OrderJpaEntity;

public interface OrderJpaRepository extends JpaRepository<OrderJpaEntity, UUID> {

    Optional<OrderJpaEntity> findByOrderNumber(String orderNumber);

    /**
     * Đơn chờ trả tiền của một giỏ (BD-09), qua index một phần {@code uk_orders_pending_cart}
     * (V13). Trạng thái viết thẳng trong câu lệnh chứ không là tham số: với tham số, generic plan
     * của prepared statement không chứng minh được điều kiện {@code WHERE status =
     * 'PENDING_PAYMENT'} của index và quét cả bảng (docs/perf/superseded-order-lookup.md).
     */
    @Query(
            "SELECT o FROM OrderJpaEntity o WHERE o.cartId = :cartId AND o.status ="
                    + " com.strideshop.ordering.domain.model.OrderStatus.PENDING_PAYMENT")
    List<OrderJpaEntity> findPendingByCartId(@Param("cartId") UUID cartId);
}
