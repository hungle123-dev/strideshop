package com.strideshop.customer.application.dto;

import java.util.UUID;

import com.strideshop.customer.domain.model.AddressDetails;

/** Thêm địa chỉ vào sổ của {@code accountId}; địa chỉ đầu tiên luôn thành mặc định. */
public record AddAddressCommand(UUID accountId, AddressDetails details, boolean makeDefault) {}
