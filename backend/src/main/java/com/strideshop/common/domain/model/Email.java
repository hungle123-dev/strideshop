package com.strideshop.common.domain.model;

import java.util.Locale;
import java.util.regex.Pattern;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Địa chỉ email đã chuẩn hoá (strip, chữ thường). Kiểm tra cố ý đơn giản: chỉ email gửi tới được
 * mới chứng minh địa chỉ đúng. {@link #toString()} che bớt vì email là dữ liệu cá nhân, không được
 * lọt vào log (docs/11 §1); cần địa chỉ đầy đủ thì dùng {@link #value()}.
 */
public record Email(String value) {

    private static final int MAX_LENGTH = 254;
    private static final Pattern FORMAT = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    public Email {
        Preconditions.requireNonNull(value, "value");
        value = value.strip().toLowerCase(Locale.ROOT);
        if (value.length() > MAX_LENGTH || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid email address");
        }
    }

    public static Email of(String raw) {
        return new Email(raw);
    }

    @Override
    public String toString() {
        int at = value.indexOf('@');
        return value.charAt(0) + "***" + value.substring(at);
    }
}
