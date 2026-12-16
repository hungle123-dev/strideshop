package com.strideshop.ordering.application.dto;

import java.util.UUID;

import org.springframework.dao.OptimisticLockingFailureException;

import com.strideshop.ordering.domain.model.OrderStatus;

/**
 * Staff chuyển một đơn sang trạng thái {@code to} (ORD-10).
 *
 * @param orderNumber mã đơn trên URL, chưa kiểm định dạng
 * @param from trạng thái staff đang nhìn thấy; bắt buộc khi huỷ (WEB-16), các bước khác tuỳ chọn
 * @param trackingNo mã vận đơn; bắt buộc khi {@code to} là {@code SHIPPED}
 * @param reason lý do; bắt buộc khi {@code to} là {@code CANCELLED}
 * @param staffId tài khoản staff trong access token, ghi vào lịch sử đơn
 */
public record TransitionOrderCommand(
        String orderNumber,
        OrderStatus from,
        StaffTransition to,
        String trackingNo,
        String reason,
        UUID staffId) {

    /**
     * Đơn đã đi tiếp kể từ lúc staff mở màn hình thì không làm gì (409). Huỷ đi được từ nhiều trạng
     * thái mà hậu quả khác nhau: staff nhìn {@code PROCESSING}, bấm huỷ, còn đơn vừa {@code
     * SHIPPED} thì kho sẽ cộng lại hàng đang trên đường (BD-17). {@code version} của JPA không bắt
     * được, vì nó chỉ so hai transaction chạy chồng nhau, không biết màn hình đã cũ.
     *
     * @param current trạng thái đọc <b>trong</b> transaction sẽ ghi đơn
     */
    public void requireStillAt(OrderStatus current) {
        if (from != null && from != current) {
            throw new OptimisticLockingFailureException(
                    "Order " + orderNumber + " is " + current + ", staff saw " + from);
        }
    }
}
