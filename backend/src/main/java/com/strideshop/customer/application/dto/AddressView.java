package com.strideshop.customer.application.dto;

import java.util.UUID;

import com.strideshop.customer.domain.model.Address;
import com.strideshop.customer.domain.model.AddressDetails;

/** Một địa chỉ trong sổ; trường tuỳ chọn để trống là chuỗi rỗng. */
public record AddressView(
        UUID id,
        String fullName,
        String phone,
        String line1,
        String line2,
        String ward,
        String district,
        String province,
        boolean isDefault) {

    static AddressView of(Address address, boolean isDefault) {
        AddressDetails d = address.getDetails();
        return new AddressView(
                address.getId(),
                d.fullName(),
                d.phone(),
                d.line1(),
                d.line2(),
                d.ward(),
                d.district(),
                d.province(),
                isDefault);
    }
}
