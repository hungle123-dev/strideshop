package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.RemoveCartItemCommand;

public interface RemoveCartItemUseCase {

    CartView execute(RemoveCartItemCommand command);
}
