package com.strideshop.cart.application.port.driving;

import java.util.Optional;
import java.util.UUID;

import com.strideshop.cart.application.dto.CartContentsView;
import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.dto.CartView;

/** Chưa có giỏ, cookie sai hoặc giỏ đã mất đều đọc ra giỏ rỗng (BD-07). */
public interface CartQueryUseCase {

    CartView get(CartOwner owner);

    /** Tổng số đơn vị trong giỏ cho mini-cart (FR-CART-06). */
    int count(CartOwner owner);

    /**
     * Id giỏ của người đang gọi, cho module khác (checkout). Đây là nơi kiểm quyền: id lấy từ đây
     * thì người gọi được dùng giỏ đó, id đọc thẳng từ cookie thì chưa chắc.
     */
    Optional<UUID> findId(CartOwner owner);

    /**
     * Các dòng giỏ theo thứ tự thêm, chưa ghép tên hay giá: checkout tự lấy giá hiện tại từ catalog
     * (ORD-02), kèm phiên bản giỏ (ORD-11). Không có giỏ thì {@link CartContentsView#empty()}.
     *
     * @param cartId lấy từ {@link #findId}, không kiểm quyền lại
     */
    CartContentsView contents(UUID cartId);
}
