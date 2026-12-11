package com.strideshop.cart.infrastructure.restapi.uidto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import com.strideshop.cart.domain.model.CartLine;

/** Số lượng mới của dòng, 1–5; muốn bỏ dòng thì gọi DELETE. */
public record ChangeCartItemRequest(
        @NotNull @Min(1) @Max(CartLine.MAX_QUANTITY) Integer quantity) {}
