package com.strideshop.ordering.infrastructure.adapter;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.ordering.application.port.driven.OrderNumberPort;
import com.strideshop.ordering.domain.model.OrderNumber;

/**
 * Đếm mã đơn theo năm bằng bảng {@code ordering.order_number_counter}, mỗi năm một dòng (ORD-12,
 * TD-11, V24).
 *
 * <p>Một câu lệnh làm cả hai việc: năm chưa có dòng thì tạo với số 1; có rồi thì tăng 1. PostgreSQL
 * khóa dòng của năm tới hết transaction, nên checkout thứ hai cùng lúc phải chờ checkout thứ nhất
 * commit (hoặc rollback) rồi mới đọc được {@code last_number} mới: không bao giờ trùng số. Checkout
 * rollback thì lần tăng cũng mất theo, nên số trong năm liền nhau, không lỗ.
 *
 * <p>Vì vậy bắt buộc chạy trong transaction đặt đơn ({@code MANDATORY}): chạy riêng thì số được
 * commit ngay, đơn hỏng sau đó để lại lỗ, và khóa không còn che phần còn lại của việc đặt đơn.
 *
 * <p>Năm trong mã là năm theo giờ của cửa hàng ({@code strideshop.ordering.business-zone}, mặc định
 * Việt Nam), không phải UTC: đơn đặt lúc 0h–7h sáng 1/1 giờ Việt Nam mang năm mới, số 000001.
 */
@Component
public class OrderNumberCounterAdapter implements OrderNumberPort {

    private final JdbcClient jdbc;
    private final Clock clock;
    private final ZoneId businessZone;

    public OrderNumberCounterAdapter(
            JdbcClient jdbc,
            Clock clock,
            @Value("${strideshop.ordering.business-zone:Asia/Ho_Chi_Minh}") ZoneId businessZone) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.businessZone = businessZone;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public OrderNumber next() {
        int year = LocalDate.ofInstant(clock.instant(), businessZone).getYear();
        long number =
                jdbc.sql(
                                """
                                INSERT INTO ordering.order_number_counter AS c (year, last_number)
                                VALUES (:year, 1)
                                ON CONFLICT (year) DO UPDATE SET last_number = c.last_number + 1
                                RETURNING last_number
                                """)
                        .param("year", year)
                        .query(Long.class)
                        .single();
        // quá 999.999 đơn trong năm: OrderNumber ném lỗi, transaction rollback, bộ đếm không đổi
        return OrderNumber.of(year, number);
    }
}
