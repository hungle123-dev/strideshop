package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.common.application.UseCase;

public interface AddCartItemUseCase extends UseCase<AddCartItemCommand, CartView> {}
