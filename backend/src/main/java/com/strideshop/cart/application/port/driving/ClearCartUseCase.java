package com.strideshop.cart.application.port.driving;

import java.util.UUID;

/**
 * Xóa hết dòng của giỏ khi đơn đã chắc chắn (COD xác nhận, thẻ đã trả — M3 plan D-6). Giỏ không có
 * thì thôi, không lỗi. Chạy trong transaction của bên gọi nếu có.
 */
public interface ClearCartUseCase {

    void clear(UUID cartId);
}
