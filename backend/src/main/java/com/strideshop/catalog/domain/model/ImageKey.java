package com.strideshop.catalog.domain.model;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Tên của một ảnh admin tải lên trong kho ảnh (ADM-02), ví dụ {@code products/<uuid>.webp}. Tên do
 * server sinh, không lấy tên file của người tải: không trùng, không có ký tự lạ.
 *
 * <p>DB và API dùng {@link #toUrl()}, đường dẫn trên chính domain của web ({@code
 * /media/products/…}). Web lấy file từ kho, nên đổi kho hay đổi domain không phải sửa dữ liệu.
 */
@Getter
@EqualsAndHashCode
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ImageKey {

    private static final String URL_PREFIX = "/media/";
    private static final Pattern URL =
            Pattern.compile(
                    "/media/(products/[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.([a-z]+))");

    private final String value;
    private final ImageFormat format;

    public static ImageKey generate(ImageFormat format) {
        Preconditions.requireNonNull(format, "format");
        return new ImageKey("products/" + UUID.randomUUID() + "." + format.getExtension(), format);
    }

    /** Rỗng khi {@code url} không phải ảnh trong kho của mình. */
    public static Optional<ImageKey> fromUrl(String url) {
        Matcher matcher = URL.matcher(url);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        for (ImageFormat format : ImageFormat.values()) {
            if (format.getExtension().equals(matcher.group(2))) {
                return Optional.of(new ImageKey(matcher.group(1), format));
            }
        }
        return Optional.empty();
    }

    public String toUrl() {
        return URL_PREFIX + value;
    }
}
