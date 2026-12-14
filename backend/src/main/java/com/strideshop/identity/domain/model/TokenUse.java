package com.strideshop.identity.domain.model;

/** Kết quả khi ai đó đưa một refresh token ra đổi, xem {@link Session#use}. */
public enum TokenUse {
    /** Token còn dùng được: đã đánh dấu dùng xong, cấp token mới. */
    ACCEPTED,
    /** Token vừa được dùng vài giây trước: hai tab cùng đổi một lúc. Thử lại, phiên vẫn còn. */
    RACED,
    /** Token đã dùng từ lâu mà quay lại: có hai người cùng giữ nó. Phiên đã bị hủy. */
    REUSED,
    /** Phiên đã hết hạn, đã đăng xuất hoặc đã bị hủy trước đó. */
    SESSION_ENDED
}
