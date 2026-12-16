package com.strideshop.inventory.infrastructure.config;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.strideshop.common.web.idempotency.IdempotencyFilter;
import com.strideshop.common.web.idempotency.IdempotencyStore;

/**
 * Chỉnh kho bắt buộc {@code Idempotency-Key} (ADM-03): "+50" gửi hai lần vì bấm đúp hay mất mạng
 * thì kho thừa 50 đôi không có thật. Khác với sửa sản phẩm, ở đây không có {@code version} chặn lần
 * hai.
 *
 * <p>Filter chỉ chạy với POST, nên {@code PUT /admin/skus/{id}} của catalog không bị ảnh hưởng.
 * Đứng sau lớp gác cổng, cùng lý do với {@code CheckoutIdempotencyConfig}.
 */
@Configuration
public class StockAdjustmentIdempotencyConfig {

    @Bean
    FilterRegistrationBean<IdempotencyFilter> stockAdjustmentIdempotencyFilter(
            IdempotencyStore store,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver,
            Clock clock) {
        FilterRegistrationBean<IdempotencyFilter> registration =
                new FilterRegistrationBean<>(
                        new IdempotencyFilter(store, exceptionResolver, clock));
        registration.addUrlPatterns("/api/v1/admin/skus/*");
        registration.setOrder(SecurityFilterProperties.DEFAULT_FILTER_ORDER + 10);
        return registration;
    }
}
