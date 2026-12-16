package com.strideshop.ordering.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.dto.StaffOrderDetailView;
import com.strideshop.ordering.application.port.driving.GetStaffOrderUseCase;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.application.port.driving.GetRefundStatusUseCase;

import lombok.RequiredArgsConstructor;

/** Như {@link GetOrderService}, không kiểm chủ đơn và trả thêm phần nội bộ. */
@Service
@RequiredArgsConstructor
public class GetStaffOrderService implements GetStaffOrderUseCase {

    private final OrderAccess access;
    private final GetRefundStatusUseCase refunds;

    @Override
    @Transactional(readOnly = true)
    public StaffOrderDetailView get(String orderNumber) {
        Order order = access.openForStaff(orderNumber);
        RefundStatus refund =
                order.isRefundRequired() ? refunds.refundStatus(order.getId()) : RefundStatus.NONE;
        return StaffOrderDetailView.from(order, refund);
    }
}
