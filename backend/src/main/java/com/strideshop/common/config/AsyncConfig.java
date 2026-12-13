package com.strideshop.common.config;

import java.util.Map;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Bật {@code @Async} (REV-03): method chạy trên virtual thread khác, nơi gọi không chờ. Dùng
 * executor mặc định của Spring Boot ({@code spring.threads.virtual.enabled}), mỗi việc một thread.
 *
 * <p><b>Không đặt {@code spring.task.execution.simple.concurrency-limit}</b>: khi chạm giới hạn,
 * executor bắt thread gọi đứng chờ. Thread gọi ở đây đang ở bước sau commit và còn giữ kết nối DB,
 * nên chờ là treo lại đúng như trước REV-03. Số việc ghi DB cùng lúc đã do connection pool giới
 * hạn.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    /** MDC gắn với thread: chép sang để log của việc nền vẫn có {@code requestId} (NFR-OBS-01). */
    @Bean
    TaskDecorator mdcTaskDecorator() {
        return task -> {
            Map<String, String> context = MDC.getCopyOfContextMap();
            if (context == null) {
                return task;
            }
            return () -> {
                MDC.setContextMap(context);
                try {
                    task.run();
                } finally {
                    MDC.clear();
                }
            };
        };
    }
}
