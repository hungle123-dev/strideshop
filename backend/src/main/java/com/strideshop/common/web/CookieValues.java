package com.strideshop.common.web;

import java.util.UUID;

/**
 * Cookie dùng chung giữa các module ở tầng web. Infrastructure của module này không được gọi
 * infrastructure của module khác (ArchUnit), nên tên cookie giỏ và cách đọc nó nằm ở đây cho cả
 * {@code cart} (đặt cookie) lẫn {@code ordering} (checkout đọc giỏ).
 *
 * <p>Thuộc tính {@code strideshop.web.cookie-secure} áp cho mọi cookie của app. Mặc định {@code
 * true} (review M4 R-2): môi trường nào quên đặt thì cookie vẫn chỉ đi qua HTTPS. Chỉ máy dev, test
 * và E2E chạy {@code http://localhost} mới tắt.
 */
public final class CookieValues {

    /** Cookie định danh giỏ guest (FR-CART-03), do {@code cart} đặt. */
    public static final String CART_ID = "cart_id";

    /** Thuộc tính bật cờ {@code Secure} cho mọi cookie (NFR-SEC-03). */
    public static final String SECURE_PROPERTY = "${strideshop.web.cookie-secure:true}";

    private CookieValues() {}

    /** Giá trị không phải UUID (sửa tay, cookie cũ) coi như không có, không báo lỗi (BD-07). */
    public static UUID parseUuid(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
