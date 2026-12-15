package com.strideshop.ordering.domain.model;

import com.strideshop.common.domain.model.PhoneNumber;
import com.strideshop.common.domain.util.Preconditions;

/**
 * Địa chỉ giao hàng (FR-CHK-01), chép vào đơn như ảnh chụp nên khách sửa sổ địa chỉ sau này không
 * làm đổi đơn cũ.
 *
 * <p>Bắt buộc: họ tên, số điện thoại, line1, tỉnh/thành. Trường tuỳ chọn lưu chuỗi rỗng, không bao
 * giờ {@code null}. Số điện thoại chuẩn hoá về dạng trong nước ({@code +84 90…} → {@code 090…},
 * {@link PhoneNumber}). {@link #toString()} che dữ liệu cá nhân.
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

    public ShippingAddress {
        fullName = required(fullName, "fullName");
        phone = new PhoneNumber(required(phone, "phone")).value();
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
