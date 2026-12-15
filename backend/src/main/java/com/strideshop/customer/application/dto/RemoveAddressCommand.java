package com.strideshop.customer.application.dto;

import java.util.UUID;

public record RemoveAddressCommand(UUID accountId, UUID addressId) {}
