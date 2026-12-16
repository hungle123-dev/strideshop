package com.strideshop.catalog.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ImageKeyTest {

    private static final String ID = "0b9f1c9e-6f0a-4d7e-9a43-5a1f3a3f2b10";

    @ParameterizedTest
    @EnumSource
    void generatedKey_comesBackFromItsUrl(ImageFormat format) {
        ImageKey key = ImageKey.generate(format);

        assertThat(key.getValue()).startsWith("products/").endsWith("." + format.getExtension());
        assertThat(key.toUrl()).isEqualTo("/media/" + key.getValue());
        assertThat(ImageKey.fromUrl(key.toUrl())).contains(key);
        assertThat(ImageKey.fromUrl(key.toUrl()).orElseThrow().getFormat()).isEqualTo(format);
    }

    @Test
    void everyKeyIsNew() {
        assertThat(ImageKey.generate(ImageFormat.PNG))
                .isNotEqualTo(ImageKey.generate(ImageFormat.PNG));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "https://evil.example/media/products/" + ID + ".png",
                "//evil.example/products/" + ID + ".png",
                "/media/products/../" + ID + ".png",
                "/media/products/" + ID + ".svg",
                "/media/products/" + ID + ".png?x=1",
                "/media/products/" + ID,
                "/media/products/shoe.png",
                "/media/backups/" + ID + ".png",
                "/seed-img/runner/red/TC0001/1"
            })
    void anythingElse_isNotOurs(String url) {
        assertThat(ImageKey.fromUrl(url)).isEmpty();
    }
}
