package com.strideshop.customer.application.dto;

import java.util.UUID;

import com.strideshop.customer.domain.model.AddressDetails;

/** Thay nội dung một địa chỉ, và đặt làm mặc định nếu {@code makeDefault}. */
public record EditAddressCommand(
        UUID accountId, UUID addressId, AddressDetails details, boolean makeDefault) {}
