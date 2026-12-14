package com.strideshop.cart.application.port.driving;

import com.strideshop.cart.application.dto.MergeCartCommand;
import com.strideshop.cart.application.dto.MergedCartView;

/**
 * Đưa giỏ lúc chưa đăng nhập vào tài khoản (FR-CART-04). Gọi lại bao nhiêu lần, lần lượt hay cùng
 * lúc, cũng không cộng thêm.
 */
public interface MergeCartUseCase {

    MergedCartView merge(MergeCartCommand command);
}
