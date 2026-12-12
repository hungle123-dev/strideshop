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

        /**
         * {@code STRIPE_WEBHOOK_SECRET} ({@code whsec_...}): kiểm chữ ký {@code Stripe-Signature}.
         * Trống thì mọi webhook bị từ chối 400. Lấy ở Dashboard → Webhooks, hoặc in ra bởi {@code
         * stripe listen} khi chạy local. Không bao giờ commit.
         */
        private String webhookSecret = "";

        /** Webhook ký quá lâu trước lúc nhận thì từ chối, chống gửi lại gói tin cũ (replay). */
        private Duration webhookTolerance = Duration.ofMinutes(5);

        /** Để trống là API thật; test trỏ sang WireMock. */
        private String apiBase = "";

        /** Ngắn: khách đang chờ ở bước thanh toán; lỗi thì 503 để thử lại (REV-01). */
        private Duration connectTimeout = Duration.ofSeconds(3);

        private Duration readTimeout = Duration.ofSeconds(10);

        /** Thư viện tự gửi lại khi lỗi mạng, cùng idempotency key nên không tạo trùng. */
        private int maxNetworkRetries = 2;
    }
}
