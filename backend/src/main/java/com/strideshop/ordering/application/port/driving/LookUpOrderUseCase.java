package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.OrderDetailView;

/**
 * Khách vãng lai xem lại đơn bằng mã đơn và email lúc đặt (ORD-13; FR-ORD-05, BD-15). Đơn của tài
 * khoản cũng theo luật này. Chỉ để xem: không có thao tác nào đi từ đây.
 */
public interface LookUpOrderUseCase {

    /**
     * @return đơn đã che số điện thoại, địa chỉ, email ({@link OrderDetailView#masked})
     * @throws com.strideshop.ordering.domain.exception.OrderNotFoundException sai mã, sai email,
     *     hay không có đơn: cùng một câu trả lời, người ngoài không biết mã nào có thật
     */
    OrderDetailView lookUp(String orderNumber, String email);
}
