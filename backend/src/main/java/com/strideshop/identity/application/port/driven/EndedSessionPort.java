package com.strideshop.identity.application.port.driven;

import java.time.Instant;

/** Phiên đăng nhập đã kết thúc từ lâu (CART-06, TD-20): xóa theo lô. */
public interface EndedSessionPort {

    /**
     * Xóa tối đa {@code limit} phiên đã kết thúc (đăng xuất, bị thu hồi hoặc hết hạn) trước {@code
     * before}, cùng mọi refresh token của chúng (FK {@code ON DELETE CASCADE}).
     *
     * @return số phiên đã xóa
     */
    int deleteEndedBefore(Instant before, int limit);
}
