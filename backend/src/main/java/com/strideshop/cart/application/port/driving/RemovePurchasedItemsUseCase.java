package com.strideshop.cart.application.port.driving;

import java.util.Map;
import java.util.UUID;

/**
 * Bỏ hàng vừa đặt ra đơn khỏi giỏ, <b>trong transaction đặt đơn</b> (REV-07, Q-2): "đặt xong" và
 * "giỏ không còn món đó" cùng đúng hoặc cùng sai. Chỉ trừ đúng số lượng trong đơn (TD-17).
 */
public interface RemovePurchasedItemsUseCase {

    /**
     * @param quotedVersion phiên bản giỏ lúc báo giá ra các dòng của đơn
     * @param purchased số lượng đã đặt theo SKU
     * @throws org.springframework.dao.OptimisticLockingFailureException giỏ không còn ở phiên bản
     *     đó: tab khác vừa sửa, hoặc vừa đặt chính giỏ này
     */
    void remove(UUID cartId, long quotedVersion, Map<UUID, Integer> purchased);
}
