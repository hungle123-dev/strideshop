package com.strideshop.cart.infrastructure.restapi.uidto;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.domain.model.CartLine;

/** {@code skuId} lấy từ PDP (D-5); số lượng 1–5 mỗi lần (FR-CART-01). */
public record AddCartItemRequest(
        @NotNull UUID skuId, @NotNull @Min(1) @Max(CartLine.MAX_QUANTITY) Integer quantity) {

    public AddCartItemCommand toCommand(CartOwner owner) {
        return new AddCartItemCommand(owner, skuId, quantity);
    }
}
