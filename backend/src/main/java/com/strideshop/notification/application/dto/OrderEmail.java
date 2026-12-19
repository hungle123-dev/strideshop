package com.strideshop.notification.application.dto;

import com.strideshop.ordering.application.dto.OrderEmailView;

/**
 * Một email đơn hàng cần gửi: chuyện gì vừa xảy ra lấy từ sự kiện, phần không đổi của đơn đọc từ
 * {@code ordering} (M6 plan D-5).
 *
 * @param trackingNo mã vận đơn, chỉ có với {@link OrderUpdate#SHIPPED}
 * @param refundOwed đơn đã hủy có tiền phải hoàn về thẻ, chỉ có nghĩa với {@link
 *     OrderUpdate#CANCELLED}. Lúc gửi email tiền mới <b>sẽ</b> được hoàn, chưa chắc đã về.
 */
public record OrderEmail(
        OrderUpdate update, OrderEmailView order, String trackingNo, boolean refundOwed) {}
