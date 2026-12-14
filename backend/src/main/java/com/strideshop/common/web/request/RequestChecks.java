package com.strideshop.common.web.request;

/**
 * Dùng luật của domain để kiểm request, thay vì viết lại luật bằng annotation: luật chỉ nằm một
 * chỗ. Gọi trong method {@code @AssertTrue} của request.
 */
public final class RequestChecks {

    private RequestChecks() {}

    /** Domain từ chối bằng {@link IllegalArgumentException}; ở tầng web đó là dữ liệu sai (400). */
    public static boolean accepts(Runnable build) {
        try {
            build.run();
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
