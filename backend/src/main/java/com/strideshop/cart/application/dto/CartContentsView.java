package com.strideshop.cart.application.dto;

import java.util.List;

/**
 * Giỏ cho checkout tự định giá (ORD-02): các dòng theo thứ tự thêm, và phiên bản giỏ lúc đọc
 * (ORD-11, M4 plan D-10). Hai thứ đọc trong <b>cùng một câu SQL</b>, nên {@code version} đúng là
 * phiên bản của chính các dòng này: đơn lưu nó để hai lần đặt cùng một giỏ không thành hai đơn.
 *
 * @param version {@code null} khi không có giỏ
 */
public record CartContentsView(Long version, List<CartItemView> items) {

    public static CartContentsView empty() {
        return new CartContentsView(null, List.of());
    }
}
