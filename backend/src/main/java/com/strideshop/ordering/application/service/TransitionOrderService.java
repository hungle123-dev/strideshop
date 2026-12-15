package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.StaffTransition;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driving.TransitionOrderUseCase;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.application.port.driving.GetRefundStatusUseCase;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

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
@Slf4j
@Service
@RequiredArgsConstructor
public class TransitionOrderService implements TransitionOrderUseCase {

    private final OrderRepositoryPort orders;
    private final OrderAdvancer advancer;
    private final OrderCanceller canceller;
    private final RefundPaymentUseCase refundPayment;
    private final GetRefundStatusUseCase refunds;
    private final Clock clock;

    @Override
    public OrderDetailView transition(TransitionOrderCommand command) {
        // Chỉ để biết đơn có không và chọn nhánh; transaction bên dưới tự đọc lại đơn.
        Order order = find(command.orderNumber());
        Instant now = Instant.now(clock);
        if (command.to() == StaffTransition.CANCELLED) {
            cancel(order, command, now);
        } else {
            advancer.advance(order.getId(), command, now);
        }
        return view(order.getId());
    }

    private void cancel(Order order, TransitionOrderCommand command, Instant now) {
        if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            throw new InvalidOrderTransitionException(
                    OrderStatus.PENDING_PAYMENT, OrderStatus.CANCELLED);
        }
        boolean paid =
                canceller.cancelForStaff(order.getId(), command.reason(), command.staffId(), now);
        if (paid) {
            refundAfterCommit(order);
        }
    }

    /** Như {@link CancelOrderService}: lỗi thì để job hoàn tiền thử lại, đơn vẫn đã huỷ. */
    private void refundAfterCommit(Order order) {
        try {
            refundPayment.refund(order.getId());
        } catch (RuntimeException e) {
            log.warn(
                    "order.cancel.refund.deferred number={}: the retry job will refund",
                    order.getNumber(),
                    e);
        }
    }

    private OrderDetailView view(UUID orderId) {
        Order order =
                orders.findById(orderId)
                        .orElseThrow(() -> new IllegalStateException("No order " + orderId));
        RefundStatus refund =
                order.isRefundRequired() ? refunds.refundStatus(orderId) : RefundStatus.NONE;
        return OrderDetailView.from(order, refund);
    }

    /** Mã sai định dạng cũng là 404, như mã không có. */
    private Order find(String orderNumber) {
        return parse(orderNumber)
                .flatMap(orders::findByNumber)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));
    }

    private static Optional<OrderNumber> parse(String raw) {
        try {
            return Optional.of(OrderNumber.parse(raw));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
