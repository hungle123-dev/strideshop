package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.ChangeCartItemCommand;
import com.strideshop.common.application.UseCase;

public interface ChangeCartItemUseCase extends UseCase<ChangeCartItemCommand, CartView> {}
