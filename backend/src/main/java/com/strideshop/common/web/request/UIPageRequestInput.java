package com.strideshop.common.web.request;

/**
 * Tham số trang nhận từ client (theo A1A): {@code page} đếm từ 1 ở API, đổi sang 0 cho tầng
 * application; {@code size} vượt trần thì hạ về trần thay vì báo lỗi.
 */
public final class UIPageRequestInput {

    /** Trần cỡ trang (docs/06 §2). */
    public static final int MAX_SIZE = 96;

    /** Cỡ trang khi client gửi {@code size <= 0}. */
    public static final int DEFAULT_SIZE = 20;

    private final int page;
    private final int size;

    private UIPageRequestInput(int page, int size) {
        this.page = page >= 1 ? page - 1 : 0;
        this.size = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
    }

    /** {@code page} đếm từ 1; nhỏ hơn 1 thì về trang đầu. */
    public static UIPageRequestInput of(int page, int size) {
        return new UIPageRequestInput(page, size);
    }

    /** Số trang đếm từ 0, dùng cho tầng application. */
    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }
}
