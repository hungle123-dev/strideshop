package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.port.driving.GetOrderUseCase;

import lombok.RequiredArgsConstructor;

/** Chi tiết một đơn, cho trang xác nhận và lịch sử đơn; quyền xem kiểm ở {@link OrderAccess}. */
@Service
@RequiredArgsConstructor
public class GetOrderService implements GetOrderUseCase {

    private final OrderAccess access;

    @Override
    @Transactional(readOnly = true)
    public OrderDetailView get(String orderNumber, OrderViewer viewer) {
        return OrderDetailView.from(access.open(orderNumber, viewer));
    }
}
