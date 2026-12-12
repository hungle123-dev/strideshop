package com.strideshop.ordering.infrastructure.adapter;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.ordering.application.port.driven.OrderNumberPort;
import com.strideshop.ordering.domain.model.OrderNumber;

/**
 * {@code nextval} không bao giờ trả cùng số cho hai transaction và không bị rollback, nên đơn hỏng
 * để lại lỗ hổng trong dãy số (chấp nhận được, mã chỉ cần duy nhất). Dãy số dừng ở 999999 cho mọi
 * năm (TD-11).
 *
 * <p>Năm trong mã là năm theo giờ của cửa hàng ({@code strideshop.ordering.business-zone}, mặc định
 * Việt Nam), không phải UTC: đơn đặt lúc 0h–7h sáng 1/1 giờ Việt Nam mang năm mới.
 */
@Component
public class OrderNumberSequenceAdapter implements OrderNumberPort {

    private final JdbcClient jdbc;
    private final Clock clock;
    private final ZoneId businessZone;

    public OrderNumberSequenceAdapter(
            JdbcClient jdbc,
            Clock clock,
            @Value("${strideshop.ordering.business-zone:Asia/Ho_Chi_Minh}") ZoneId businessZone) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.businessZone = businessZone;
    }

    @Override
    public OrderNumber next() {
        long sequence =
                jdbc.sql("SELECT nextval('ordering.order_number_seq')").query(Long.class).single();
        return OrderNumber.of(
                LocalDate.ofInstant(clock.instant(), businessZone).getYear(), sequence);
    }
}
