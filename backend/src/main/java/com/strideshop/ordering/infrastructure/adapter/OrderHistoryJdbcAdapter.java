package com.strideshop.ordering.infrastructure.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.OrderSummaryView;
import com.strideshop.ordering.application.port.driven.OrderHistoryReadPort;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

import lombok.RequiredArgsConstructor;

/**
 * Danh sách đơn bằng một câu SQL cho cả trang, không dựng {@code Order} (mỗi đơn sẽ tốn thêm hai
 * câu cho dòng hàng và lịch sử). Index và số đo ở docs/perf/customer-orders.md.
 */
@Component
@RequiredArgsConstructor
public class OrderHistoryJdbcAdapter implements OrderHistoryReadPort {

    /** {@code order_number} chỉ để hai đơn cùng thời điểm luôn ra cùng thứ tự giữa các trang. */
    private static final String PAGE =
            """
            SELECT o.order_number, o.status, o.payment_method, o.placed_at, o.total, o.currency,
                   first.product_name, first.image_url,
                   (SELECT sum(l.quantity) FROM ordering.order_line l
                     WHERE l.order_id = o.id) AS total_quantity
            FROM ordering.orders o
            JOIN ordering.order_line first ON first.order_id = o.id AND first.position = 0
            WHERE o.customer_id = :customerId
            ORDER BY o.placed_at DESC, o.order_number DESC
            LIMIT :limit OFFSET :offset
            """;

    private final JdbcClient jdbc;

    @Override
    public List<OrderSummaryView> findPage(UUID customerId, long offset, int limit) {
        return jdbc.sql(PAGE)
                .param("customerId", customerId)
                .param("limit", limit)
                .param("offset", offset)
                .query(OrderHistoryJdbcAdapter::toSummary)
                .list();
    }

    @Override
    public long count(UUID customerId) {
        return jdbc.sql("SELECT count(*) FROM ordering.orders WHERE customer_id = :customerId")
                .param("customerId", customerId)
                .query(Long.class)
                .single();
    }

    private static OrderSummaryView toSummary(ResultSet rs, int rowNum) throws SQLException {
        return new OrderSummaryView(
                rs.getString("order_number"),
                OrderStatus.valueOf(rs.getString("status")),
                PaymentMethod.valueOf(rs.getString("payment_method")),
                rs.getTimestamp("placed_at").toInstant(),
                new MoneyView(rs.getLong("total"), rs.getString("currency")),
                rs.getString("product_name"),
                rs.getString("image_url"),
                rs.getInt("total_quantity"));
    }
}
