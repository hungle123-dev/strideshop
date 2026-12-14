package com.strideshop.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.strideshop.common.web.idempotency.IdempotencyStore;

/**
 * Phần dùng chung của {@code Idempotency-Key} (docs/06 §1): nơi lưu key. Endpoint nào bắt buộc key
 * là việc của module có endpoint đó: module tự đăng ký {@code IdempotencyFilter} cho URL của mình.
 */
@Configuration
public class IdempotencyConfiguration {

    @Bean
    IdempotencyStore idempotencyStore(JdbcClient jdbc) {
        return new IdempotencyStore(jdbc);
    }
}
