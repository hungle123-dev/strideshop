package com.strideshop.ordering.infrastructure.config;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.strideshop.common.web.idempotency.IdempotencyFilter;
import com.strideshop.common.web.idempotency.IdempotencyStore;

/**
 * Đặt đơn bắt buộc {@code Idempotency-Key} (ORD-04, FR-CHK-05). Chạy sau {@code RequestIdFilter} để
 * lỗi có {@code requestId}.
 */
@Configuration
public class CheckoutIdempotencyConfig {

    @Bean
    FilterRegistrationBean<IdempotencyFilter> checkoutIdempotencyFilter(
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
