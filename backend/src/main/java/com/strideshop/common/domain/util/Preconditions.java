package com.strideshop.common.domain.util;

/**
 * Guard clause khi dựng domain object, ném {@link IllegalArgumentException} kèm tên field. Chỉ dùng
 * ở factory và method nghiệp vụ nhận dữ liệu từ ngoài vào, không rải khắp nơi. Trả lại value để gán
 * inline.
 */
public final class Preconditions {

    private Preconditions() {}

    public static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException("%s must not be null".formatted(fieldName));
        }
        return value;
    }

    public static String requireNotBlank(String value, String fieldName) {
        if (StringUtils.isBlank(value)) {
            throw new IllegalArgumentException("%s must not be blank".formatted(fieldName));
        }
        return value;
    }
}
