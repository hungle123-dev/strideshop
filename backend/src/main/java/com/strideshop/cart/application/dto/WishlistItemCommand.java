package com.strideshop.cart.application.dto;

import java.util.UUID;

public record WishlistItemCommand(UUID accountId, String colorwayCode) {}
