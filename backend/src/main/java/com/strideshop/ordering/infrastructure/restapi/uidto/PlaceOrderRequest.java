package com.strideshop.ordering.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.strideshop.common.domain.model.Email;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Đặt đơn (docs/06 §4.3). Không có dòng hàng hay giá (FR-CHK-09). Sai định dạng thì 400 {@code
 * VALIDATION_FAILED} ở đây, trước khi tới domain: email và số điện thoại được kiểm bằng chính
 * {@link Email} và {@link ShippingAddress} nên luật chỉ nằm một chỗ.
 */
public record PlaceOrderRequest(
        @NotBlank @Size(max = 254) String email,
        @NotNull @Valid Address shippingAddress,
        @NotNull ShippingMethod shippingMethod,
        @NotNull PaymentMethod paymentMethod) {

    public record Address(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Size(max = 30) String phone,
            @NotBlank @Size(max = 100) String line1,
            @Size(max = 100) String line2,
            @Size(max = 100) String ward,
            @Size(max = 100) String district,
            @NotBlank @Size(max = 100) String province) {

        ShippingAddress toDomain() {
            return new ShippingAddress(fullName, phone, line1, line2, ward, district, province);
        }

        @JsonIgnore
        @Schema(hidden = true)
        @AssertTrue(message = "phone must be a Vietnamese number with 10-11 digits") boolean isPhoneValid() {
            return phone == null || phone.isBlank() || accepts(this::toDomain);
        }
    }

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "email is not a valid address") boolean isEmailValid() {
        return email == null || email.isBlank() || accepts(() -> new Email(email));
    }

    public PlaceOrderCommand toCommand(UUID cartId) {
        return new PlaceOrderCommand(
                cartId,
                new Email(email),
                shippingAddress.toDomain(),
                shippingMethod,
                paymentMethod);
    }

    /** Domain từ chối bằng {@link IllegalArgumentException}; ở tầng web đó là dữ liệu sai (400). */
    private static boolean accepts(Runnable build) {
        try {
            build.run();
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
