package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.MergeWishlistCommand;

public interface MergeWishlistUseCase {
    void execute(MergeWishlistCommand command);
}
