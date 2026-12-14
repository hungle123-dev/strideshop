package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartView;

public interface AddCartItemUseCase {

    CartView execute(AddCartItemCommand command);
}
