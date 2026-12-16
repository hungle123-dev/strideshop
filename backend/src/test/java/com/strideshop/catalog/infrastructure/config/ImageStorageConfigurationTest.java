package com.strideshop.catalog.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.strideshop.catalog.infrastructure.adapter.S3ImageStorageAdapter;
import com.strideshop.catalog.infrastructure.adapter.UnconfiguredImageStorageAdapter;

class ImageStorageConfigurationTest {

    private final ImageStorageConfiguration configuration = new ImageStorageConfiguration();

    @Test
    void everythingSet_usesS3() {
        assertThat(configuration.imageStorage(complete()))
                .isInstanceOf(S3ImageStorageAdapter.class);
    }

    static Stream<Consumer<ImageStorageProperties>> oneThingMissing() {
        return Stream.of(
                p -> p.setEndpoint(""),
                p -> p.setBucket(""),
                p -> p.setAccessKeyId(" "),
                p -> p.setSecretAccessKey(""));
    }

    /** A half-filled .env must not keep the whole shop from starting. */
    @ParameterizedTest
    @MethodSource
    void oneThingMissing(Consumer<ImageStorageProperties> remove) {
        ImageStorageProperties properties = complete();
        remove.accept(properties);

        assertThat(configuration.imageStorage(properties))
                .isInstanceOf(UnconfiguredImageStorageAdapter.class);
    }

    private static ImageStorageProperties complete() {
        ImageStorageProperties properties = new ImageStorageProperties();
        properties.setEndpoint("http://localhost:1");
        properties.setBucket("shop");
        properties.setAccessKeyId("id");
        properties.setSecretAccessKey("secret");
        return properties;
    }
}
