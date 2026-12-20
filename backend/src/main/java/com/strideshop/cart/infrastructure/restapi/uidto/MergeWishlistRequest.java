package com.strideshop.cart.infrastructure.restapi.uidto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.strideshop.cart.application.dto.MergeWishlistCommand;

public record MergeWishlistRequest(
        @NotEmpty @Size(max = 100) List<@NotNull @Pattern(regexp = "[A-Z0-9]{4,12}") String> colorwayCodes) {
    public MergeWishlistCommand toCommand(UUID accountId) {
        return new MergeWishlistCommand(accountId, colorwayCodes);
    }
}
