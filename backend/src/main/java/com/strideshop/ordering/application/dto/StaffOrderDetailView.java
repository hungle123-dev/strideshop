package com.strideshop.ordering.application.dto;

import java.time.Instant;
import java.util.List;

import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.StatusChange;
import com.strideshop.payment.application.dto.RefundStatus;

/**
 * Chi tiết đơn cho staff (WEB-16): những gì khách thấy, cộng phần nội bộ không trả cho khách.
 *
 * @param order đúng như khách thấy
 * @param trackingNo mã vận đơn; rỗng khi chưa gửi
 * @param history các lần đổi trạng thái kèm ghi chú nội bộ, cũ nhất trước
 * @param nextSteps staff đưa đơn đi đâu được từ trạng thái hiện tại
 */
public record StaffOrderDetailView(
        OrderDetailView order,
        String trackingNo,
        List<Change> history,
        List<StaffTransition> nextSteps) {

    /**
     * @param byStaff tài khoản khác người đặt đã đổi. Hệ thống, khách, và staff xử lý đơn mua của
     *     chính mình là {@code false}
     * @param note lý do huỷ, mã vận đơn, mã thanh toán…
     */
    public record Change(OrderStatus status, Instant at, boolean byStaff, String note) {

        static Change from(StatusChange change, Order order) {
            boolean byStaff = change.by() != null && !order.isPlacedBy(change.by());
            return new Change(change.to(), change.at(), byStaff, change.note());
        }
    }

    public static StaffOrderDetailView from(Order order, RefundStatus refundStatus) {
        return new StaffOrderDetailView(
                OrderDetailView.from(order, refundStatus),
                order.getTrackingNo() == null ? "" : order.getTrackingNo(),
                order.getHistory().stream().map(change -> Change.from(change, order)).toList(),
                StaffTransition.availableFrom(order.getStatus()));
    }
}
