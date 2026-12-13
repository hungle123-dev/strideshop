package com.strideshop.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

/** NFR-OBS-01: log lines of {@code @Async} work keep the id of the request that started it. */
class AsyncConfigTest {

    private final TaskDecorator decorator = new AsyncConfig().mdcTaskDecorator();

    @AfterEach
    void clear() {
        MDC.clear();
    }

    @Test
    void requestId_followsTheTaskToItsThread_andIsRemovedAfterwards() throws Exception {
        AtomicReference<String> during = new AtomicReference<>();
        AtomicReference<String> after = new AtomicReference<>();
        MDC.put("requestId", "req-1");

        Runnable task = decorator.decorate(() -> during.set(MDC.get("requestId")));
        Thread.ofVirtual()
                .start(
                        () -> {
                            task.run();
                            after.set(MDC.get("requestId"));
                        })
                .join();

        assertThat(during).hasValue("req-1");
        assertThat(after).hasNullValue();
    }

    @Test
    void withoutARequest_theTaskRunsAsIs() {
        MDC.clear();
        AtomicReference<Boolean> ran = new AtomicReference<>(false);

        decorator.decorate(() -> ran.set(true)).run();

        assertThat(ran).hasValue(true);
    }
}
