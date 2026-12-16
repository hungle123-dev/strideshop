package com.strideshop.catalog.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.strideshop.catalog.application.port.driven.ImageStoragePort;
import com.strideshop.catalog.infrastructure.adapter.S3ImageStorageAdapter;
import com.strideshop.catalog.infrastructure.adapter.UnconfiguredImageStorageAdapter;

import lombok.extern.slf4j.Slf4j;

/**
 * Đủ địa chỉ, bucket và key thì dùng S3. Thiếu một trong số đó thì cửa hàng vẫn chạy, chỉ không tải
 * ảnh lên được.
 */
@Slf4j
@Configuration
@EnableConfigurationProperties(ImageStorageProperties.class)
public class ImageStorageConfiguration {

    @Bean
    ImageStoragePort imageStorage(ImageStorageProperties properties) {
        if (!properties.isComplete()) {
            log.warn(
                    "catalog.images=NONE: IMAGE_S3_ENDPOINT, _BUCKET, _ACCESS_KEY_ID and"
                            + " _SECRET_ACCESS_KEY must all be set, images cannot be uploaded");
            return new UnconfiguredImageStorageAdapter();
        }
        log.info("catalog.images=S3 endpoint={}", properties.getEndpoint());
        return new S3ImageStorageAdapter(properties);
    }
}
