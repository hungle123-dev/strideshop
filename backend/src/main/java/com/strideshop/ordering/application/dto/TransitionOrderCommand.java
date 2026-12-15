package com.strideshop.ordering.application.dto;

import java.util.UUID;

/**
 * Staff chuyển một đơn sang trạng thái {@code to} (ORD-10).
 *
 * @param orderNumber mã đơn trên URL, chưa kiểm định dạng
 * @param trackingNo mã vận đơn; bắt buộc khi {@code to} là {@code SHIPPED}
 * @param reason lý do; bắt buộc khi {@code to} là {@code CANCELLED}
 * @param staffId tài khoản staff trong access token, ghi vào lịch sử đơn
 */
public record TransitionOrderCommand(
        String orderNumber, StaffTransition to, String trackingNo, String reason, UUID staffId) {}
