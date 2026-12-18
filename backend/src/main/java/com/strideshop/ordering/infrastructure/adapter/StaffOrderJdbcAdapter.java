package com.strideshop.ordering.infrastructure.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.StaffOrderFilter;
import com.strideshop.ordering.application.dto.StaffOrderSummaryView;
import com.strideshop.ordering.application.port.driven.StaffOrderReadPort;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;

/**
 * Danh sách đơn cho staff bằng một câu SQL cho cả trang (ORD-10), như {@link
 * OrderHistoryJdbcAdapter}. Chỉ thêm điều kiện cho trường lọc có giá trị, để PostgreSQL không phải
 * đoán kiểu của tham số {@code NULL}.
 *
 * <p>Ngày lọc là ngày theo giờ cửa hàng ({@code strideshop.ordering.business-zone}), như mã đơn:
 * staff ở Việt Nam chọn "15/12" thì muốn đơn đặt trong ngày 15/12 giờ Việt Nam, không phải giờ UTC.
 */
@Component
public class StaffOrderJdbcAdapter implements StaffOrderReadPort {

    /**
     * Chọn đơn của trang trước ({@code p}), rồi mới cộng số lượng cho riêng các đơn đó. Để {@code
     * sum} cùng cấp với {@code OFFSET} thì PostgreSQL cộng cả những đơn bị bỏ qua: trang cuối của
     * 50.000 đơn mất gần một giây (docs/perf/staff-orders.md).
     *
     * <p>{@code order_number} chỉ để hai đơn cùng thời điểm luôn ra cùng thứ tự giữa các trang.
     */
    private static final String PAGE =
            """
            SELECT p.*,
                   (SELECT sum(l.quantity) FROM ordering.order_line l
                     WHERE l.order_id = p.id) AS total_quantity
            FROM (
                SELECT o.id, o.order_number, o.status, o.payment_method, o.placed_at, o.total,
                       o.currency, o.email, o.ship_full_name
                FROM ordering.orders o%s
                ORDER BY o.placed_at DESC, o.order_number DESC LIMIT :limit OFFSET :offset
            ) p
            ORDER BY p.placed_at DESC, p.order_number DESC
            """;

    private final JdbcClient jdbc;
    private final ZoneId businessZone;

    public StaffOrderJdbcAdapter(
            JdbcClient jdbc,
            @Value("${strideshop.ordering.business-zone:Asia/Ho_Chi_Minh}") ZoneId businessZone) {
        this.jdbc = jdbc;
        this.businessZone = businessZone;
    }

    @Override
    public List<StaffOrderSummaryView> findPage(StaffOrderFilter filter, long offset, int limit) {
        Map<String, Object> params = new LinkedHashMap<>();
        String where = where(filter, params);
        params.put("limit", limit);
        params.put("offset", offset);
        return jdbc.sql(PAGE.formatted(where))
                .params(params)
                .query(StaffOrderJdbcAdapter::toSummary)
                .list();
    }

    @Override
    public long count(StaffOrderFilter filter) {
        Map<String, Object> params = new LinkedHashMap<>();
        String where = where(filter, params);
        return jdbc.sql("SELECT count(*) FROM ordering.orders o" + where)
                .params(params)
                .query(Long.class)
                .single();
    }

    private String where(StaffOrderFilter filter, Map<String, Object> params) {
        List<String> conditions = new ArrayList<>();
        if (filter.status() != null) {
            conditions.add("o.status = :status");
            params.put("status", filter.status().name());
        }
        if (filter.from() != null) {
            conditions.add("o.placed_at >= :fromAt");
            params.put(
                    "fromAt", Timestamp.from(filter.from().atStartOfDay(businessZone).toInstant()));
        }
        if (filter.to() != null) {
            // Hết ngày `to`: trước 0 giờ ngày hôm sau.
            conditions.add("o.placed_at < :toAt");
            params.put(
                    "toAt",
                    Timestamp.from(filter.to().plusDays(1).atStartOfDay(businessZone).toInstant()));
        }
        // Khớp đúng (U-6). Mã đơn dùng uk của order_number; email và số điện thoại chưa có index:
        // quét bảng vẫn nhanh ở quy mô hiện tại (perf/staff-orders.md), thêm index khi bảng lớn.
        if (filter.orderNumber() != null) {
            conditions.add("o.order_number = :orderNumber");
            params.put("orderNumber", filter.orderNumber());
        }
        if (filter.email() != null) {
            conditions.add("o.email = :email");
            params.put("email", filter.email());
        }
        if (filter.phone() != null) {
            conditions.add("o.ship_phone = :phone");
            params.put("phone", filter.phone());
        }
        if (filter.unmatched()) {
            conditions.add("FALSE");
        }
        return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
    }

    private static StaffOrderSummaryView toSummary(ResultSet rs, int rowNum) throws SQLException {
        return new StaffOrderSummaryView(
                rs.getString("order_number"),
                OrderStatus.valueOf(rs.getString("status")),
                PaymentMethod.valueOf(rs.getString("payment_method")),
                rs.getTimestamp("placed_at").toInstant(),
                new MoneyView(rs.getLong("total"), rs.getString("currency")),
                rs.getString("email"),
                rs.getString("ship_full_name"),
                rs.getInt("total_quantity"));
    }
}
