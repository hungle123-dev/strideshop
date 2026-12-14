package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.ChangeCartItemCommand;

public interface ChangeCartItemUseCase {

    CartView execute(ChangeCartItemCommand command);
}
