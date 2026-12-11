package com.strideshop.pricing.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

/**
 * Cấu hình tính giá, prefix {@code strideshop.pricing} (M3 plan D-5). Số tiền theo đơn vị nhỏ nhất
 * của {@code currency} (BD-05).
 */
@ConfigurationProperties(prefix = "strideshop.pricing")
@Data
public class PricingProperties {

    private Shipping shipping = new Shipping();

    /** Giao hàng tiêu chuẩn: miễn phí từ {@code freeThreshold}, dưới đó trả {@code flatFee}. */
    @Data
    public static class Shipping {
        private String currency = "VND";
        private long freeThreshold = 2_000_000;
        private long flatFee = 30_000;
    }
}
