package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.port.driving.GetOrderUseCase;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.application.port.driving.GetRefundStatusUseCase;

import lombok.RequiredArgsConstructor;

/**
 * Chi tiết một đơn, cho trang xác nhận và lịch sử đơn; quyền xem kiểm ở {@link OrderAccess}. Đơn
 * phải hoàn tiền thì hỏi module payment đã hoàn xong chưa (ORD-09).
 */
@Service
@RequiredArgsConstructor
public class GetOrderService implements GetOrderUseCase {

    private final OrderAccess access;
    private final GetRefundStatusUseCase refunds;

    @Override
    @Transactional(readOnly = true)
    public OrderDetailView get(String orderNumber, OrderViewer viewer) {
        Order order = access.open(orderNumber, viewer);
        RefundStatus refund =
                order.isRefundRequired() ? refunds.refundStatus(order.getId()) : RefundStatus.NONE;
        return OrderDetailView.from(order, refund);
    }
}
