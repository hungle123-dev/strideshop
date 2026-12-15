package com.strideshop.customer.infrastructure.restapi.uidto.response;

import java.util.List;
import java.util.UUID;

import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.dto.AddressView;

/**
 * Sổ địa chỉ cho frontend: địa chỉ mặc định đứng đầu.
 *
 * @param maxAddresses giới hạn của sổ (FR-ACC-05), để frontend không chép hằng số
 */
public record AddressBookResponse(List<AddressResponse> addresses, int maxAddresses) {

    public static AddressBookResponse from(AddressBookView view) {
        return new AddressBookResponse(
                view.addresses().stream().map(AddressResponse::from).toList(), view.maxAddresses());
    }

    /** Trường tuỳ chọn để trống là chuỗi rỗng. */
    public record AddressResponse(
            UUID id,
            String fullName,
            String phone,
            String line1,
            String line2,
            String ward,
            String district,
            String province,
            boolean isDefault) {

        static AddressResponse from(AddressView view) {
            return new AddressResponse(
                    view.id(),
                    view.fullName(),
                    view.phone(),
                    view.line1(),
                    view.line2(),
                    view.ward(),
                    view.district(),
                    view.province(),
                    view.isDefault());
        }
    }
}
