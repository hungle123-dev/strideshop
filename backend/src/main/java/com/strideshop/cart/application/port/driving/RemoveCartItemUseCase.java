package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.RemoveCartItemCommand;
import com.strideshop.common.application.UseCase;

public interface RemoveCartItemUseCase extends UseCase<RemoveCartItemCommand, CartView> {}
