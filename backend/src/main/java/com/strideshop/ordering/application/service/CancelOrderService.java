package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.port.driving.CancelOrderUseCase;
import com.strideshop.ordering.application.port.driving.GetOrderUseCase;
import com.strideshop.ordering.domain.exception.PaymentNotSettledException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.payment.application.port.driving.RefundPaymentUseCase;
import com.strideshop.payment.application.port.driving.SettlePaymentUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Member huỷ đơn (ORD-09; FR-ORD-06, ADR-0013). Bản thân <b>không</b> mở transaction: có hai lần
 * gọi cổng thanh toán (hỏi tiền trước khi huỷ đơn còn chờ, hoàn tiền sau khi huỷ đơn đã trả), và
 * chờ mạng không được giữ connection (G4.06, REV-03). Mỗi lần ghi là một transaction ngắn.
 *
 * <table>
 *   <caption>Huỷ theo trạng thái đơn</caption>
 *   <tr><th>Đơn đang ở</th><th>Huỷ thì</th></tr>
 *   <tr><td>{@code PENDING_PAYMENT}</td><td>Hỏi cổng trước, như job hết hạn. Tiền không thể về →
 *       {@link PendingOrderCloser}: đóng thanh toán, nhả hàng giữ, đơn {@code CANCELLED}. Tiền
 *       vừa về → đơn đã {@code PAID}, huỷ như dòng dưới. Chưa rõ → 503, đơn không đổi.</td></tr>
 *   <tr><td>{@code PAID}</td><td>{@link OrderCanceller} (một transaction), rồi hoàn tiền
 *       <b>sau</b> commit. Cổng lỗi lúc đó thì đơn vẫn huỷ, job hoàn tiền thử lại.</td></tr>
 *   <tr><td>{@code CONFIRMED_COD}</td><td>{@link OrderCanceller}; không có tiền để hoàn.</td></tr>
 *   <tr><td>khác</td><td>409</td></tr>
 * </table>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CancelOrderService implements CancelOrderUseCase {

    private final OrderAccess access;
    private final SettlePaymentUseCase settlePayment;
    private final PendingOrderCloser closer;
    private final OrderCanceller canceller;
    private final RefundPaymentUseCase refundPayment;
    private final GetOrderUseCase getOrder;
    private final Clock clock;

    @Override
    public OrderDetailView cancel(String orderNumber, UUID customerId) {
        OrderViewer viewer = OrderViewer.customer(customerId);
        // Chỉ để kiểm quyền và chọn nhánh; mỗi transaction bên dưới tự đọc lại đơn.
        Order order = access.open(orderNumber, viewer);
        if (!cancelledWhilePending(order)) {
            boolean paid = canceller.cancelForCustomer(order.getId(), Instant.now(clock));
            if (paid) {
                refundAfterCommit(order);
            }
        }
        return getOrder.get(orderNumber, viewer);
    }

    /**
     * Đơn còn chờ tiền thì hỏi cổng rồi đóng. {@code false}: không đóng ở đây, vì đơn không (còn)
     * chờ tiền; {@link OrderCanceller} đọc lại và quyết: {@code PAID} thì huỷ và hoàn, đã kết thúc
     * thì 409.
     */
    private boolean cancelledWhilePending(Order order) {
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            return false;
        }
        String number = order.getNumber().value();
        switch (settlePayment.settle(order.getId())) {
            case UNDECIDED -> throw new PaymentNotSettledException(number);
            case PAID -> {
                // Khách vừa trả xong (webhook chưa tới, hoặc tới trước): đơn đã PAID.
                return false;
            }
            case CLOSABLE -> {
                // tiền không thể về nữa: đóng đơn ở dưới
            }
        }
        return switch (closer.cancel(order.getId(), Instant.now(clock))) {
            case CLOSED -> true;
            case PAID, ENDED -> false;
            case PAYMENT_OPEN -> throw new PaymentNotSettledException(number);
        };
    }

    /**
     * Đơn đã huỷ và nợ hoàn tiền đã commit: giờ mới gọi cổng. Lỗi thì không ném: đơn huỷ rồi, khách
     * thấy "đang hoàn tiền", job thử lại mỗi phút.
     */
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
}
