package com.strideshop.cart.application.dto;

import java.util.UUID;

public record AddCartItemCommand(CartOwner owner, UUID skuId, int quantity) {}
