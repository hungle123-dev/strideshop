package com.strideshop.catalog.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.strideshop.catalog.domain.exception.ImageStorageUnavailableException;
import com.strideshop.catalog.domain.model.ImageFormat;
import com.strideshop.catalog.domain.model.ImageKey;
import com.strideshop.catalog.infrastructure.config.ImageStorageProperties;

/** No storage, or one that does not answer: 503, never 500. */
class ImageStorageUnavailableTest {

    private static final ImageKey KEY = ImageKey.generate(ImageFormat.PNG);

    @Test
    void notConfigured_everythingIs503() {
        UnconfiguredImageStorageAdapter storage = new UnconfiguredImageStorageAdapter();

        assertThatThrownBy(() -> storage.presignUpload(KEY, 10))
                .isInstanceOf(ImageStorageUnavailableException.class)
                .hasFieldOrPropertyWithValue("code", "IMAGE_STORAGE_UNAVAILABLE");
        assertThatThrownBy(() -> storage.find(KEY))
                .isInstanceOf(ImageStorageUnavailableException.class);
    }

    @Test
    void storageDown_isUnavailable() {
        try (S3ImageStorageAdapter storage = new S3ImageStorageAdapter(nobodyListens())) {
            assertThatThrownBy(() -> storage.find(KEY))
                    .isInstanceOf(ImageStorageUnavailableException.class);
        }
    }

    /** In docker compose the browser reaches the storage under another name than the backend. */
    @Test
    void uploadUrl_usesTheAddressTheBrowserKnows() {
        ImageStorageProperties properties = nobodyListens();
        properties.setUploadEndpoint("https://images.example");
        try (S3ImageStorageAdapter storage = new S3ImageStorageAdapter(properties)) {
            assertThat(storage.presignUpload(KEY, 10).url())
                    .hasScheme("https")
                    .hasHost("images.example")
                    .hasPath("/shop/" + KEY.getValue());
        }
    }

    private static ImageStorageProperties nobodyListens() {
        ImageStorageProperties properties = new ImageStorageProperties();
        properties.setEndpoint("http://localhost:1");
        properties.setBucket("shop");
        properties.setAccessKeyId("id");
        properties.setSecretAccessKey("secret");
        properties.setConnectTimeout(Duration.ofMillis(300));
        return properties;
    }
}
