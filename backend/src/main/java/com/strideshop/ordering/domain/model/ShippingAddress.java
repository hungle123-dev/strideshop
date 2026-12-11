package com.strideshop.ordering.domain.model;

import java.util.regex.Pattern;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Địa chỉ giao hàng (FR-CHK-01), chép vào đơn như ảnh chụp nên khách sửa sổ địa chỉ sau này không
 * làm đổi đơn cũ.
 *
 * <p>Bắt buộc: họ tên, số điện thoại, line1, tỉnh/thành. Trường tuỳ chọn lưu chuỗi rỗng, không bao
 * giờ {@code null}. Số điện thoại chuẩn hoá về dạng trong nước ({@code +84 90…} → {@code 090…}).
 * {@link #toString()} che dữ liệu cá nhân.
 */
public record ShippingAddress(
        String fullName,
        String phone,
        String line1,
        String line2,
        String ward,
        String district,
        String province) {

    private static final int MAX_FIELD_LENGTH = 100;
    private static final Pattern PHONE_SEPARATORS = Pattern.compile("[\\s.\\-()]");
    private static final Pattern VN_PHONE = Pattern.compile("0\\d{9,10}");

    public ShippingAddress {
        fullName = required(fullName, "fullName");
        phone = normalizePhone(required(phone, "phone"));
        line1 = required(line1, "line1");
        line2 = optional(line2, "line2");
        ward = optional(ward, "ward");
        district = optional(district, "district");
        province = required(province, "province");
    }

    @Override
    public String toString() {
        return "ShippingAddress[province=" + province + ", other fields hidden]";
    }

    private static String normalizePhone(String raw) {
        String digits = PHONE_SEPARATORS.matcher(raw).replaceAll("");
        if (digits.startsWith("+84")) {
            digits = "0" + digits.substring(3);
        } else if (digits.startsWith("84") && digits.length() >= 11) {
            digits = "0" + digits.substring(2);
        }
        if (!VN_PHONE.matcher(digits).matches()) {
            throw new IllegalArgumentException(
                    "Phone must be a Vietnamese number with 10-11 digits");
        }
        return digits;
    }

    private static String required(String value, String name) {
        return optional(Preconditions.requireNotBlank(value, name), name);
    }

    private static String optional(String value, String name) {
        String v = value == null ? "" : value.strip();
        if (v.length() > MAX_FIELD_LENGTH) {
            throw new IllegalArgumentException(
                    name + " must be at most " + MAX_FIELD_LENGTH + " chars");
        }
        return v;
    }
}
