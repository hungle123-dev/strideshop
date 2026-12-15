package com.strideshop.payment.application.dto;

/** Tiền của một đơn đã huỷ đang ở đâu (ORD-09): để khách thấy "đang hoàn" hay "đã hoàn". */
public enum RefundStatus {
    /** Không có gì để hoàn: đơn chưa trả trực tuyến, hoặc chưa ai yêu cầu hoàn. */
    NONE,
    /** Đã yêu cầu hoàn, cổng chưa hoàn xong (gọi sau commit, job thử lại nếu lỗi). */
    PENDING,
    /** Cổng đã hoàn toàn bộ. */
    REFUNDED
}
