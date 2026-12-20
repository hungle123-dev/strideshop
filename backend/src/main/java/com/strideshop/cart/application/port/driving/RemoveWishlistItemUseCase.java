package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.WishlistItemCommand;

public interface RemoveWishlistItemUseCase {
    void execute(WishlistItemCommand command);
}
