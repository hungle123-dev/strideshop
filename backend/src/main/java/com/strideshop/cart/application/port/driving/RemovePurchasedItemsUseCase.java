package com.strideshop.cart.application.port.driving;

import java.util.Map;
import java.util.UUID;

/**
 * Bỏ hàng đã mua khỏi giỏ khi đơn đã chắc chắn (COD xác nhận, thẻ đã trả — M3 plan D-6). Chỉ trừ
 * đúng số lượng trong đơn, món khách vừa thêm vẫn còn (TD-17). Giỏ không có thì thôi, không lỗi.
 * Chạy trong transaction của bên gọi nếu có.
 */
public interface RemovePurchasedItemsUseCase {

    /**
     * @param purchased số lượng đã mua theo SKU
     */
    void remove(UUID cartId, Map<UUID, Integer> purchased);
}
