package com.strideshop.ordering.infrastructure.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

/** Cấu hình cổng thanh toán, prefix {@code strideshop.payment} (M3 plan D-4). */
@ConfigurationProperties(prefix = "strideshop.payment")
@Data
public class PaymentProperties {

    private Stripe stripe = new Stripe();

    @Data
    public static class Stripe {

        /** {@code STRIPE_SECRET_KEY}; trống thì dùng cổng giả. Không bao giờ commit. */
        private String secretKey = "";

        /** Để trống là API thật; test trỏ sang WireMock. */
        private String apiBase = "";

        /**
         * Ngắn vì lúc gọi Stripe transaction đặt đơn vẫn đang giữ khóa dòng tồn kho (xem {@code
         * PlaceOrderService}).
         */
        private Duration connectTimeout = Duration.ofSeconds(3);

        private Duration readTimeout = Duration.ofSeconds(10);

        /** Thư viện tự gửi lại khi lỗi mạng, cùng idempotency key nên không tạo trùng. */
        private int maxNetworkRetries = 2;
    }
}
