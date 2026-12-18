package com.strideshop.customer.infrastructure.restapi.uidto;

import static com.strideshop.common.web.request.RequestChecks.accepts;

import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.strideshop.customer.application.dto.AddAddressCommand;
import com.strideshop.customer.application.dto.EditAddressCommand;
import com.strideshop.customer.domain.model.AddressDetails;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Thêm hoặc sửa một địa chỉ (docs/06 §4.4). Cùng trường và luật với {@code shippingAddress} khi đặt
 * đơn; sai thì 400 {@code VALIDATION_FAILED} ở đây. Số điện thoại kiểm bằng chính {@link
 * AddressDetails} nên luật chỉ nằm một chỗ.
 *
 * @param makeDefault đặt làm địa chỉ mặc định; bỏ trống là {@code false}. Địa chỉ đầu tiên của sổ
 *     luôn thành mặc định
 */
public record AddressRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Size(max = 30) String phone,
        @NotBlank @Size(max = 100) String line1,
        @Size(max = 100) String line2,
        // Từ 01/07/2025 địa chỉ hành chính còn hai cấp: tỉnh và xã/phường (REV-07, U-11). Bắt
        // buộc ở đầu vào, không ở domain: đơn và địa chỉ cũ để trống phường vẫn đọc lại được.
        @NotBlank @Size(max = 100) String ward,
        // Cấp huyện không còn; giữ trường cho địa chỉ cũ, web không hỏi nữa.
        @Size(max = 100) String district,
        @NotBlank @Size(max = 100) String province,
        Boolean makeDefault) {

    public AddAddressCommand toAddCommand(UUID accountId) {
        return new AddAddressCommand(accountId, details(), Boolean.TRUE.equals(makeDefault));
    }

    public EditAddressCommand toEditCommand(UUID accountId, UUID addressId) {
        return new EditAddressCommand(
                accountId, addressId, details(), Boolean.TRUE.equals(makeDefault));
    }

    private AddressDetails details() {
        return new AddressDetails(fullName, phone, line1, line2, ward, district, province);
    }

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "phone must be a Vietnamese number with 10-11 digits") boolean isPhoneValid() {
        return phone == null || phone.isBlank() || accepts(this::details);
    }
}
