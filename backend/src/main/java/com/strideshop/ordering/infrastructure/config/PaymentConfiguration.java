package com.strideshop.ordering.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.strideshop.ordering.application.port.driven.PaymentGatewayPort;
import com.strideshop.ordering.infrastructure.adapter.FakePaymentGateway;
import com.strideshop.ordering.infrastructure.adapter.StripePaymentGateway;
import com.stripe.StripeClient;

import lombok.extern.slf4j.Slf4j;

/** Chọn cổng thanh toán lúc khởi động: có key Stripe thì Stripe, không thì cổng giả (D-4). */
@Slf4j
@Configuration
@EnableConfigurationProperties(PaymentProperties.class)
public class PaymentConfiguration {

    @Bean
    PaymentGatewayPort paymentGateway(PaymentProperties properties) {
        PaymentProperties.Stripe config = properties.getStripe();
        if (config.getSecretKey() == null || config.getSecretKey().isBlank()) {
            log.warn("payment.gateway=FAKE: STRIPE_SECRET_KEY is not set, no card is charged");
            return new FakePaymentGateway();
        }
        log.info("payment.gateway=STRIPE");
        return new StripePaymentGateway(stripeClient(config));
    }

    public static StripeClient stripeClient(PaymentProperties.Stripe config) {
        StripeClient.StripeClientBuilder builder =
                StripeClient.builder()
                        .setApiKey(config.getSecretKey())
                        .setConnectTimeout(Math.toIntExact(config.getConnectTimeout().toMillis()))
                        .setReadTimeout(Math.toIntExact(config.getReadTimeout().toMillis()))
                        .setMaxNetworkRetries(config.getMaxNetworkRetries());
        if (config.getApiBase() != null && !config.getApiBase().isBlank()) {
            builder.setApiBase(config.getApiBase());
        }
        return builder.build();
    }
}
