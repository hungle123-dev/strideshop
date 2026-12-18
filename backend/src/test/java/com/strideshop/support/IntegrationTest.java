package com.strideshop.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.strideshop.common.messaging.outbox.EventsInFlight;

/**
 * Full application context on a real PostgreSQL and RabbitMQ (Testcontainers). Every integration
 * test uses this same annotation so Spring caches one context — and one set of containers — for the
 * whole run. Name the class {@code *IT} so Failsafe runs it.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({
    PostgresTestcontainer.class,
    SeaweedFsTestcontainer.class,
    RabbitMqTestcontainer.class,
    EventsInFlight.class,
    AsyncTasks.class,
    SentMails.class,
    ProbeEvents.class
})
public @interface IntegrationTest {}
