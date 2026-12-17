package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.StaffTransition;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.application.port.driving.TransitionOrderUseCase;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;

import lombok.RequiredArgsConstructor;

/**
 * Staff xử lý đơn (ORD-10; FR-ORD-09). Giống {@link CancelOrderService}, bản thân <b>không</b> mở
 * transaction: huỷ đơn đã trả thì gọi cổng hoàn tiền <b>sau</b> commit (ADR-0013).
 *
 * <ul>
 *   <li>{@code PROCESSING}, {@code SHIPPED}, {@code DELIVERED}: {@link OrderAdvancer}, một
 *       transaction chỉ ghi đơn.
 *   <li>{@code CANCELLED}: {@link OrderCanceller}, cùng transaction với lúc khách huỷ: lưu đơn
 *       trước, hàng về kho, ghi nợ hoàn. Đơn {@code SHIPPED} chỉ được huỷ khi hàng <b>đã về tới
 *       kho</b> (BD-17): lần bấm huỷ chính là staff xác nhận điều đó, nên kho cộng ngay.
 *   <li>Đơn còn chờ tiền không huỷ ở đây (409): tiền có thể đang về, chỉ khách hoặc job hết hạn
 *       đóng được đơn đó sau khi hỏi cổng.
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class TransitionOrderService implements TransitionOrderUseCase {

    private final OrderAccess access;
    private final OrderAdvancer advancer;
    private final OrderCanceller canceller;
    private final OrderRefunds refunds;
    private final Clock clock;

    @Override
    public OrderDetailView transition(TransitionOrderCommand command) {
        // Chỉ để biết đơn có không và chọn nhánh; transaction bên dưới tự đọc lại đơn.
        Order order = access.openForStaff(command.orderNumber());
        Instant now = Instant.now(clock);
        if (command.to() == StaffTransition.CANCELLED) {
            cancel(order, command, now);
        } else {
            advancer.advance(order.getId(), command, now);
        }
        Order after = access.openForStaff(command.orderNumber());
        return OrderDetailView.from(after, refunds.statusOf(after));
    }

    private void cancel(Order order, TransitionOrderCommand command, Instant now) {
        if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            throw new InvalidOrderTransitionException(
                    OrderStatus.PENDING_PAYMENT, OrderStatus.CANCELLED);
        }
        boolean paid = canceller.cancelForStaff(order.getId(), command, now);
        if (paid) {
            refunds.refundAfterCommit(order);
        }
    }
}
