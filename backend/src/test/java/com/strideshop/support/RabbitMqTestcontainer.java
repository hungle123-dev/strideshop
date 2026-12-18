package com.strideshop.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.rabbitmq.RabbitMQContainer;

/**
 * A real RabbitMQ for integration tests (EVT-02): confirms, time-outs that send a message back and
 * redelivery are the broker's work, a mock would prove nothing. Same image as docker-compose.yml.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RabbitMqTestcontainer {

    public static final String IMAGE = "rabbitmq:4.3-management-alpine";

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitmq() {
        return new RabbitMQContainer(IMAGE);
    }
}
