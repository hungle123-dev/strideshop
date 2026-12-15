package com.strideshop.customer.domain.model;

import com.strideshop.common.domain.model.PhoneNumber;
import com.strideshop.common.domain.util.Preconditions;

/**
 * Nội dung một địa chỉ trong sổ (FR-ACC-05): cùng luật với địa chỉ giao hàng của đơn (FR-CHK-01) để
 * địa chỉ đã lưu luôn đặt đơn được. Bắt buộc họ tên, số điện thoại, line1, tỉnh/thành; trường tuỳ
 * chọn là chuỗi rỗng, không bao giờ {@code null}; mỗi trường tối đa 100 ký tự. {@link #toString()}
 * che dữ liệu cá nhân.
 */
public record AddressDetails(
        String fullName,
        String phone,
        String line1,
        String line2,
        String ward,
        String district,
        String province) {

    public static final int MAX_FIELD_LENGTH = 100;

    public AddressDetails {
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
        return "AddressDetails[province=" + province + ", other fields hidden]";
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
