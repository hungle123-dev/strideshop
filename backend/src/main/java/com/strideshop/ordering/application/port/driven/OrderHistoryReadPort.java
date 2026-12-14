package com.strideshop.ordering.application.port.driven;

import java.util.List;
import java.util.UUID;

import com.strideshop.ordering.application.dto.OrderSummaryView;

/** Đọc danh sách đơn của một tài khoản, không dựng lại aggregate. */
public interface OrderHistoryReadPort {

    /** Mới nhất trước. */
    List<OrderSummaryView> findPage(UUID customerId, long offset, int limit);

    long count(UUID customerId);
}
