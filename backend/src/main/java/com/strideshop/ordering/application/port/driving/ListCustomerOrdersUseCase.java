package com.strideshop.ordering.application.port.driving;

import java.util.UUID;

import org.springframework.data.domain.Page;

import com.strideshop.ordering.application.dto.OrderSummaryView;

/** Lịch sử đơn của một tài khoản, mới nhất trước (FR-ORD-04). */
public interface ListCustomerOrdersUseCase {

    /**
     * @param page đếm từ 0
     */
    Page<OrderSummaryView> list(UUID customerId, int page, int size);
}
