package com.strideshop.payment.infrastructure.config;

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

        private Duration readTimeout = Duration.ofSeconds(8);

        /**
         * Thư viện tự gửi lại khi lỗi mạng, cùng idempotency key nên không tạo trùng. Một lần là đủ
         * cho lỗi mạng thoáng qua; thêm lần nữa chỉ làm khách chờ lâu hơn khi Stripe sập (TD-15).
         */
        private int maxNetworkRetries = 1;

        /**
         * Một lời gọi Stripe chậm nhất mất bao lâu, tính cả các lần thư viện tự thử lại (PAY-01,
         * TD-15): mỗi lần tối đa kết nối cộng đọc, giữa hai lần thư viện chờ 0,5 s, 1 s, 2 s… tối
         * đa 5 s. Mặc định: 2 × (3 s + 8 s) + 0,5 s = 22,5 s. Khách ở bước thanh toán không chờ quá
         * con số này; job tính phần giờ còn lại theo nó ({@code WORK_BUDGET}).
         */
        public Duration worstCallTime() {
            Duration call = connectTimeout.plus(readTimeout);
            Duration total = call.multipliedBy(maxNetworkRetries + 1L);
            for (int retry = 1; retry <= maxNetworkRetries; retry++) {
                long millis = Math.min(500L << Math.min(retry - 1, 10), 5_000L);
                total = total.plusMillis(millis);
            }
            return total;
        }
    }
}
