package com.strideshop.cart.application.port.driven;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Giỏ vãng lai đã gộp vào giỏ của tài khoản nào (REV-08, V32). Giỏ vãng lai bị xóa khi gộp; đơn
 * chưa trả đặt từ giỏ đó mà kết thúc sau khi khách đăng nhập thì hàng về giỏ của tài khoản.
 */
public interface MergedCartsPort {

    void record(UUID guestCartId, UUID customerId, Instant now);

    Optional<UUID> customerOf(UUID guestCartId);

    /** Xóa các dòng gộp trước {@code before}; trả về số dòng đã xóa. */
    int purge(Instant before);
}
