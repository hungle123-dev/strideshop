package com.strideshop.cart.application.port.driving;

import java.util.Map;
import java.util.UUID;

/**
 * Đưa hàng của một đơn kết thúc mà chưa trả tiền về lại giỏ (REV-07, B-7), trong transaction đóng
 * đơn của bên gọi: khách bấm "Đổi cách thanh toán" thì checkout mở ngay sau đó phải thấy hàng.
 */
public interface RestoreCartItemsUseCase {

    /**
     * Thành viên: giỏ của tài khoản, chưa có thì tạo. Khách vãng lai: giỏ {@code guestCartId},
     * không còn (hoặc đã thuộc tài khoản) thì bỏ qua.
     *
     * @param orderNumber đơn vừa kết thúc; giỏ ghi lại để báo khách (REV-08)
     * @param customerId người đặt đơn; {@code null} với khách vãng lai
     * @param guestCartId giỏ đã đặt ra đơn, chỉ dùng khi {@code customerId} là {@code null}
     */
    void restore(String orderNumber, UUID customerId, UUID guestCartId, Map<UUID, Integer> items);
}
