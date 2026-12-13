package com.strideshop.support;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.core.task.TaskDecorator;

/**
 * Lets an integration test wait for {@code @Async} work (REV-03: the cart is emptied after the
 * response, on another thread). Spring Boot runs every task through all {@link TaskDecorator}
 * beans; {@link #decorate} is called when the task is handed over, before the request that started
 * it returns, so {@link #awaitIdle()} right after a response never misses a task. Call it before
 * reading what the task writes, and in {@code @AfterEach} before deleting rows it may still touch.
 */
@TestConfiguration(proxyBeanMethods = false)
public class AsyncTasks implements TaskDecorator {

    private final AtomicInteger running = new AtomicInteger();

    @Override
    public Runnable decorate(Runnable task) {
        running.incrementAndGet();
        return () -> {
            try {
                task.run();
            } finally {
                running.decrementAndGet();
            }
        };
    }

    public void awaitIdle() {
        await().atMost(Duration.ofSeconds(30))
                .pollInterval(Duration.ofMillis(10))
                .until(() -> running.get() == 0);
    }
}
