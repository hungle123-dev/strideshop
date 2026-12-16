package com.strideshop.catalog.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.strideshop.catalog.domain.exception.InvalidImageException;

class ImageFormatTest {

    @ParameterizedTest
    @CsvSource({"image/jpeg, JPEG, jpg", "image/png, PNG, png", "image/webp, WEBP, webp"})
    void ofContentType(String contentType, ImageFormat format, String extension) {
        assertThat(ImageFormat.ofContentType(contentType)).isEqualTo(format);
        assertThat(format.getExtension()).isEqualTo(extension);
        assertThat(format.getContentType()).isEqualTo(contentType);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"image/svg+xml", "image/gif", "text/html", "IMAGE/PNG", ""})
    void otherTypes_areRefused(String contentType) {
        assertThatThrownBy(() -> ImageFormat.ofContentType(contentType))
                .isInstanceOf(InvalidImageException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_IMAGE");
    }

    /** Each content belongs to exactly one format. */
    @ParameterizedTest
    @CsvSource({
        "FFD8FFE000104A4649460001, JPEG",
        "89504E470D0A1A0A0000000D, PNG",
        "524946461A00000057454250, WEBP"
    })
    void matches_looksAtTheContent(String hex, ImageFormat expected) {
        byte[] head = HexFormat.of().parseHex(hex);

        assertThat(Arrays.stream(ImageFormat.values()).filter(f -> f.matches(head)))
                .containsExactly(expected);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"", "RIFF", "RIFF....WAVE", "....WEBP....", "<html><body>", "<svg xmlns="})
    void otherContent_matchesNothing(String content) {
        byte[] head = content.getBytes(StandardCharsets.US_ASCII);

        assertThat(ImageFormat.values()).noneMatch(format -> format.matches(head));
    }

    @Test
    void shortHead_isNotAnImage() {
        assertThat(ImageFormat.JPEG.matches(new byte[] {(byte) 0xFF, (byte) 0xD8})).isFalse();
    }
}
