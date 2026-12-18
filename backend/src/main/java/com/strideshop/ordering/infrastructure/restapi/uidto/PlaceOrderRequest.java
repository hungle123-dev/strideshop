package com.strideshop.ordering.infrastructure.restapi.uidto;

import static com.strideshop.common.web.request.RequestChecks.accepts;

import java.util.Currency;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Đặt đơn (docs/06 §4.3). Không có dòng hàng hay giá (FR-CHK-09); {@code expectedTotal} là tổng
 * khách đã thấy, server chỉ đem so với tổng tự tính (BD-12). Sai định dạng thì 400 {@code
 * VALIDATION_FAILED} ở đây, trước khi tới domain: email và số điện thoại được kiểm bằng chính
 * {@link Email} và {@link ShippingAddress} nên luật chỉ nằm một chỗ.
 */
public record PlaceOrderRequest(
        @NotBlank @Size(max = 254) String email,
        @NotNull @Valid Address shippingAddress,
        @NotNull ShippingMethod shippingMethod,
        @NotNull PaymentMethod paymentMethod,
        @NotNull @Valid ExpectedTotal expectedTotal,
        @NotNull @PositiveOrZero Long expectedCartVersion) {

    /**
     * Cùng dạng với {@code total} của {@code /checkout/quote}: {@code { "amount", "currency" }}.
     */
    public record ExpectedTotal(
            @NotNull @PositiveOrZero Long amount,
            @NotBlank @Size(min = 3, max = 3) String currency) {

        Money toDomain() {
            return Money.ofMinor(amount, Currency.getInstance(currency));
        }

        @JsonIgnore
        @Schema(hidden = true)
        @AssertTrue(message = "currency must be an ISO 4217 code") boolean isCurrencyValid() {
            return amount == null
                    || currency == null
                    || currency.length() != 3
                    || accepts(this::toDomain);
        }
    }

    public record Address(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Size(max = 30) String phone,
            @NotBlank @Size(max = 100) String line1,
            @Size(max = 100) String line2,
            // Từ 01/07/2025 địa chỉ hành chính còn hai cấp: tỉnh và xã/phường (REV-07, U-11). Bắt
            // buộc ở đầu vào, không ở domain: đơn và địa chỉ cũ để trống phường vẫn đọc lại được.
            @NotBlank @Size(max = 100) String ward,
            // Cấp huyện không còn; giữ trường cho địa chỉ cũ, web không hỏi nữa.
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

    public PlaceOrderCommand toCommand(UUID customerId, UUID cartId) {
        return new PlaceOrderCommand(
                customerId,
                cartId,
                new Email(email),
                shippingAddress.toDomain(),
                shippingMethod,
                paymentMethod,
                expectedTotal.toDomain(),
                expectedCartVersion);
    }
}
