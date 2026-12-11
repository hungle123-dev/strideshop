package com.strideshop.ordering.application.port.driving;

import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;

/** Đặt đơn từ giỏ: giữ hàng all-or-nothing rồi tạo đơn, trong một transaction (ORD-03). */
public interface PlaceOrderUseCase {

    /**
     * @throws com.strideshop.ordering.domain.exception.CartEmptyException giỏ rỗng hoặc không có
     * @throws com.strideshop.ordering.domain.exception.CartItemUnavailableException giỏ có sản phẩm
     *     đã ngừng bán
     * @throws com.strideshop.inventory.domain.exception.StockShortageException một hoặc nhiều SKU
     *     không đủ hàng; không SKU nào bị giữ, không đơn nào được tạo (FR-CHK-03)
     */
    PlacedOrderView place(PlaceOrderCommand command);
}
