package com.strideshop.cart.application.port.driven;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Giỏ nào đang có đơn thẻ chờ trả tiền (BD-09). Đơn đó cần giỏ: trả xong thì bỏ hàng đã mua khỏi
 * giỏ, đặt lại từ giỏ thì thay đơn cũ. Dọn giỏ (CART-06) không được xóa những giỏ này.
 *
 * <p>Module {@code ordering} trả lời câu này (adapter ở {@code ordering.infrastructure}), nhưng
 * {@code cart} không được gọi {@code ordering}: {@code ordering} đã gọi {@code cart} nên gọi ngược
 * là vòng phụ thuộc. Vì vậy {@code cart} khai báo port, {@code ordering} cài đặt nó.
 */
public interface OpenCheckoutPort {

    Set<UUID> cartsWithOpenCheckout(Collection<UUID> cartIds);
}
