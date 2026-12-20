package com.strideshop.cart.application.dto;

import java.util.List;

import com.strideshop.cart.domain.model.Wishlist;

public record WishlistView(List<String> colorwayCodes) {
    public static WishlistView from(Wishlist wishlist) {
        return new WishlistView(wishlist.colorwayCodes());
    }
}
