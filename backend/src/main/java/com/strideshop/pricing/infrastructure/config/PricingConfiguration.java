package com.strideshop.pricing.infrastructure.config;

import java.util.Currency;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.strideshop.common.domain.model.Money;
import com.strideshop.pricing.domain.model.ShippingPolicy;

/**
 * Dựng {@link ShippingPolicy} từ cấu hình; cấu hình sai (tiền âm, mã tiền lạ) thì lỗi lúc khởi
 * động.
 */
@Configuration
@EnableConfigurationProperties(PricingProperties.class)
public class PricingConfiguration {

    @Bean
    ShippingPolicy shippingPolicy(PricingProperties properties) {
        PricingProperties.Shipping shipping = properties.getShipping();
        Currency currency = Currency.getInstance(shipping.getCurrency());
        return new ShippingPolicy(
                Money.ofMinor(shipping.getFreeThreshold(), currency),
                Money.ofMinor(shipping.getFlatFee(), currency));
    }
}
