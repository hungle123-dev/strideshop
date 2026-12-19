package com.strideshop.notification.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

/** Email đơn hàng (NOTI-01), prefix {@code strideshop.notification}. */
@ConfigurationProperties(prefix = "strideshop.notification")
@Data
public class NotificationProperties {

    /** Gốc của link trong email (trang đơn, trang tra cứu); không bao giờ lấy từ request. */
    private String linkBase = "http://localhost:3000";

    private String mailFrom = "StrideShop <no-reply@strideshop.local>";

    /** Địa chỉ khách viết tới khi cần hỗ trợ: email gửi từ địa chỉ không nhận thư trả lời. */
    private String supportEmail = "hotro@strideshop.example";
}
