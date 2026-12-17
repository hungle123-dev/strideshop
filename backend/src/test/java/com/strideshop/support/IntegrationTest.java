package com.strideshop.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Full application context on a real PostgreSQL (Testcontainers). Every integration test uses this
 * same annotation so Spring caches one context — and one container — for the whole run. Name the
 * class {@code *IT} so Failsafe runs it.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({
    PostgresTestcontainer.class,
    SeaweedFsTestcontainer.class,
    AsyncTasks.class,
    SentMails.class,
    ProbeEvents.class
})
public @interface IntegrationTest {}
