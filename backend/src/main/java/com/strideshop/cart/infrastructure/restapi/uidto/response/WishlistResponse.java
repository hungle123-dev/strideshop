package com.strideshop.cart.infrastructure.restapi.uidto.response;

import java.util.List;

import com.strideshop.cart.application.dto.WishlistView;

public record WishlistResponse(List<String> colorwayCodes) {
    public static WishlistResponse from(WishlistView view) {
        return new WishlistResponse(view.colorwayCodes());
    }
}
