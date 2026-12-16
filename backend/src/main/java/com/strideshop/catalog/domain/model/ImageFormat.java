package com.strideshop.catalog.domain.model;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import com.strideshop.catalog.domain.exception.InvalidImageException;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Các loại ảnh sản phẩm nhận (ADM-02). Không nhận SVG: nó là tài liệu XML, chứa được script.
 *
 * <p>Đuôi file và {@code Content-Type} do người tải lên khai, nên loại thật của file lấy từ vài
 * byte đầu của nội dung.
 */
@Getter
@RequiredArgsConstructor
public enum ImageFormat {
    JPEG("image/jpeg", "jpg") {
        @Override
        public boolean matches(byte[] head) {
            return startsWith(head, 0, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
        }
    },
    PNG("image/png", "png") {
        @Override
        public boolean matches(byte[] head) {
            return startsWith(head, 0, new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
        }
    },
    WEBP("image/webp", "webp") {
        /** {@code RIFF}, 4 byte độ dài, rồi {@code WEBP}. */
        @Override
        public boolean matches(byte[] head) {
            return startsWith(head, 0, ascii("RIFF")) && startsWith(head, 8, ascii("WEBP"));
        }
    };

    /** Số byte đầu file đủ để {@link #matches} nhận ra mọi loại. */
    public static final int HEAD_BYTES = 12;

    /** Cỡ tối đa của một ảnh: 5 MB. */
    public static final long MAX_BYTES = 5L * 1024 * 1024;

    private final String contentType;
    private final String extension;

    /** Nội dung bắt đầu bằng {@code head} có đúng là loại ảnh này không. */
    public abstract boolean matches(byte[] head);

    public static ImageFormat ofContentType(String contentType) {
        return Arrays.stream(values())
                .filter(format -> format.contentType.equals(contentType))
                .findFirst()
                .orElseThrow(
                        () ->
                                new InvalidImageException(
                                        "Images must be JPEG, PNG or WebP, got " + contentType));
    }

    private static boolean startsWith(byte[] bytes, int from, byte[] expected) {
        int to = from + expected.length;
        return bytes.length >= to && Arrays.equals(bytes, from, to, expected, 0, expected.length);
    }

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }
}
