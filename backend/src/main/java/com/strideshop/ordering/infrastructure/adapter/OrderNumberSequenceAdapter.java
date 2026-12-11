package com.strideshop.ordering.infrastructure.adapter;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.strideshop.ordering.application.port.driven.OrderNumberPort;
import com.strideshop.ordering.domain.model.OrderNumber;

import lombok.RequiredArgsConstructor;

/**
 * {@code nextval} không bao giờ trả cùng số cho hai transaction và không bị rollback, nên đơn hỏng
 * để lại lỗ hổng trong dãy số (chấp nhận được, mã chỉ cần duy nhất).
 */
@Component
@RequiredArgsConstructor
public class OrderNumberSequenceAdapter implements OrderNumberPort {

    private final JdbcClient jdbc;
    private final Clock clock;

    @Override
    public OrderNumber next() {
        long sequence =
                jdbc.sql("SELECT nextval('ordering.order_number_seq')").query(Long.class).single();
        return OrderNumber.of(LocalDate.now(clock).getYear(), sequence);
    }
}
