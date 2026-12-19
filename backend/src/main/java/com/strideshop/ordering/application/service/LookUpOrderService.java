package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.port.driving.LookUpOrderUseCase;
import com.strideshop.ordering.domain.model.Order;

import lombok.RequiredArgsConstructor;

/** Quyền xem kiểm ở {@link OrderAccess#openWithEmail}; kết quả luôn là bản đã che. */
@Service
@RequiredArgsConstructor
public class LookUpOrderService implements LookUpOrderUseCase {

    private final OrderAccess access;
    private final OrderRefunds refunds;

    @Override
    @Transactional(readOnly = true)
    public OrderDetailView lookUp(String orderNumber, String email) {
        Order order = access.openWithEmail(orderNumber, email);
        return OrderDetailView.from(order, refunds.statusOf(order)).masked();
    }
}
