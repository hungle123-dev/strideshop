package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;

/** Staff đưa đơn qua các bước xử lý, giao hàng, hoặc huỷ (ORD-10; FR-ORD-09). */
public interface TransitionOrderUseCase {

    /**
     * @return đơn sau khi chuyển; huỷ đơn đã trả thì {@code refundStatus} là {@code PENDING} hoặc
     *     {@code REFUNDED}
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException không có đơn
     * @throws com.strideshop.ordering.domain.exception.InvalidOrderTransitionException đơn không đi
     *     được từ trạng thái hiện tại tới {@code to}
     * @throws org.springframework.dao.OptimisticLockingFailureException request khác (staff khác,
     *     khách huỷ) ghi đơn cùng lúc và thắng
     */
    OrderDetailView transition(TransitionOrderCommand command);
}
