package com.strideshop.cart.application.dto;

import java.util.List;
import java.util.UUID;

import com.strideshop.common.application.dto.MoneyView;

/**
 * Giỏ trả ra ngoài: mỗi dòng ghép số lượng với thông tin hiện tại của catalog (D-6, BD-08).
 *
 * @param id {@code null} khi khách chưa có giỏ (giỏ rỗng, BD-07)
 * @param subtotal tổng các dòng còn bán; {@code null} khi chưa có dòng nào còn bán
 */
public record CartView(UUID id, List<CartLineView> lines, int totalQuantity, MoneyView subtotal) {

    public static CartView empty() {
        return new CartView(null, List.of(), 0, null);
    }
}
