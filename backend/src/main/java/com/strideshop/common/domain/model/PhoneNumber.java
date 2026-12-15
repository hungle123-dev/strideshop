package com.strideshop.common.domain.model;

import java.util.regex.Pattern;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Số điện thoại Việt Nam đã chuẩn hoá về dạng trong nước: bỏ dấu cách, chấm, gạch, ngoặc; {@code
 * +84 90…} hay {@code 84 90…} thành {@code 090…}; còn lại 10–11 chữ số bắt đầu bằng 0.
 *
 * <p>Dùng chung cho địa chỉ giao hàng của đơn ({@code ordering}) và sổ địa chỉ ({@code customer}):
 * một luật ở một chỗ, nên địa chỉ đã lưu luôn đặt đơn được. {@link #toString()} che bớt vì đây là
 * dữ liệu cá nhân (docs/11 §1).
 */
public record PhoneNumber(String value) {

    private static final Pattern SEPARATORS = Pattern.compile("[\\s.\\-()]");
    private static final Pattern VN_PHONE = Pattern.compile("0\\d{9,10}");

    public PhoneNumber {
        Preconditions.requireNonNull(value, "value");
        String digits = SEPARATORS.matcher(value).replaceAll("");
        if (digits.startsWith("+84")) {
            digits = "0" + digits.substring(3);
        } else if (digits.startsWith("84") && digits.length() >= 11) {
            digits = "0" + digits.substring(2);
        }
        if (!VN_PHONE.matcher(digits).matches()) {
            throw new IllegalArgumentException(
                    "Phone must be a Vietnamese number with 10-11 digits");
        }
        value = digits;
    }

    @Override
    public String toString() {
        return "***" + value.substring(value.length() - 3);
    }
}
