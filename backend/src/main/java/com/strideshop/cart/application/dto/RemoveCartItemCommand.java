package com.strideshop.cart.application.dto;

import java.util.UUID;

public record RemoveCartItemCommand(CartOwner owner, UUID skuId) {}
