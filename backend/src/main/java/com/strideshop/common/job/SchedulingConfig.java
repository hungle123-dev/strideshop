package com.strideshop.common.job;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;

/**
 * Job chạy nền (ORD-07). {@code @Scheduled} hẹn giờ trong từng instance; {@code @SchedulerLock}
 * (ShedLock, bảng {@code common.shedlock}, V12) bảo đảm chạy nhiều instance thì mỗi lượt chỉ một
 * instance làm.
 *
 * <p>Khóa luôn bật, kể cả trong test: IT gọi thẳng method của job vẫn đi qua khóa. Chỉ việc hẹn giờ
 * mới tắt được, bằng {@code strideshop.scheduling.enabled=false} (profile test): job không tự chạy
 * giữa chừng một IT.
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT5M")
public class SchedulingConfig {

    @Bean
    LockProvider lockProvider(JdbcTemplate jdbcTemplate) {
        return new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(jdbcTemplate)
                        .withTableName("common.shedlock")
                        // giờ của DB, không phải của từng máy: đồng hồ lệch không làm hai máy cùng
                        // nghĩ khóa đã hết hạn
                        .usingDbTime()
                        .build());
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(
            name = "strideshop.scheduling.enabled",
            havingValue = "true",
            matchIfMissing = true)
    static class Timers {}
}
