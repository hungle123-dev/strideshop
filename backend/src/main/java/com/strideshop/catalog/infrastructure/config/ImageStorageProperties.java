package com.strideshop.catalog.infrastructure.config;

import java.time.Duration;
import java.util.stream.Stream;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;
import lombok.ToString;

/**
 * Kho ảnh S3, prefix {@code strideshop.catalog.images} (ADM-02): SeaweedFS ở máy dev và test,
 * Cloudflare R2 ở staging. Biến môi trường: docs/10 §2.
 */
@ConfigurationProperties(prefix = "strideshop.catalog.images")
@Data
public class ImageStorageProperties {

    /** Địa chỉ backend gọi kho. */
    private String endpoint = "";

    /**
     * Địa chỉ <b>trình duyệt</b> gọi kho; trống thì như {@code endpoint}. Chỉ khác khi backend chạy
     * trong Docker Compose: tên {@code seaweedfs} chỉ có nghĩa trong mạng đó. Chữ ký gồm cả host
     * nên không thay host sau khi ký được.
     */
    private String uploadEndpoint = "";

    private String region = "auto";
    private String bucket = "";
    private String accessKeyId = "";

    @ToString.Exclude private String secretAccessKey = "";

    /** Đủ để tải 5 MB trên mạng chậm. */
    private Duration uploadTtl = Duration.ofMinutes(10);

    private Duration connectTimeout = Duration.ofSeconds(3);
    private Duration readTimeout = Duration.ofSeconds(5);

    boolean isComplete() {
        return Stream.of(endpoint, bucket, accessKeyId, secretAccessKey).noneMatch(String::isBlank);
    }
}
