package com.strideshop.ordering.infrastructure.adapter;

import org.springframework.stereotype.Component;

import com.strideshop.ordering.application.port.driven.OrderNotificationPort;
import com.strideshop.ordering.domain.model.Order;

import lombok.extern.slf4j.Slf4j;

/**
 * Thay cho email ở M3 (M3 plan D-8): ghi những gì sẽ gửi ra log. Không ghi địa chỉ email đầy đủ (dữ
 * liệu cá nhân trong log). SMTP + Mailpit ở M6.
 */
@Slf4j
@Component
public class LoggingOrderNotificationAdapter implements OrderNotificationPort {

    @Override
    public void sendOrderConfirmation(Order order) {
        log.info(
                "order.confirmation.sent number={} status={} to={} total={} lines={}",
                order.getNumber(),
                order.getStatus(),
                mask(order.getEmail().value()),
                order.getCharges().total(),
                order.getLines().size());
    }

    /** {@code guest@example.com} → {@code g***@example.com}. */
    static String mask(String email) {
        int at = email.indexOf('@');
        return at <= 1
                ? "***" + email.substring(Math.max(at, 0))
                : email.charAt(0) + "***" + email.substring(at);
    }
}
