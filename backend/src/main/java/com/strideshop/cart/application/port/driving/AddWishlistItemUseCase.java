package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.WishlistItemCommand;

public interface AddWishlistItemUseCase {
    void execute(WishlistItemCommand command);
}
