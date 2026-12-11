package com.strideshop.common.domain.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class StringUtils {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

    private StringUtils() {}

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Chuỗi đã strip, hoặc {@code null} nếu rỗng. */
    public static String trimToNull(String value) {
        return isBlank(value) ? null : value.strip();
    }

    /** Slug cho URL, bỏ dấu tiếng Việt: "Giày Chạy Bộ" → "giay-chay-bo". */
    public static String toSlug(String value) {
        String ascii =
                COMBINING_MARKS
                        .matcher(Normalizer.normalize(value, Normalizer.Form.NFD))
                        .replaceAll("")
                        .replace('đ', 'd')
                        .replace('Đ', 'D')
                        .toLowerCase(Locale.ROOT);
        return NON_ALNUM.matcher(ascii).replaceAll("-").replaceAll("^-+|-+$", "");
    }
}
