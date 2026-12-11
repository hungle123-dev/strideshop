package com.strideshop.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Một nguồn thời gian cho cả hệ thống; service gọi {@code Instant.now(clock)} để test cố định được
 * giờ.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
