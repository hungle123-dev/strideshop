package com.strideshop.common.config;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.strideshop.common.web.idempotency.IdempotencyFilter;
import com.strideshop.common.web.idempotency.IdempotencyStore;

/**
 * Bật {@link IdempotencyFilter} cho các endpoint bắt buộc {@code Idempotency-Key} (docs/06 §1).
 * Thêm endpoint mới (ví dụ hoàn tiền) bằng một URL pattern ở đây. Chạy sau {@code RequestIdFilter}
 * để lỗi có {@code requestId}.
 */
@Configuration
public class IdempotencyConfiguration {

    @Bean
    IdempotencyStore idempotencyStore(JdbcClient jdbc) {
        return new IdempotencyStore(jdbc);
    }

    @Bean
    FilterRegistrationBean<IdempotencyFilter> idempotencyFilter(
            IdempotencyStore store,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver,
            Clock clock) {
        FilterRegistrationBean<IdempotencyFilter> registration =
                new FilterRegistrationBean<>(
                        new IdempotencyFilter(store, exceptionResolver, clock));
        registration.addUrlPatterns("/api/v1/checkout/orders");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}
