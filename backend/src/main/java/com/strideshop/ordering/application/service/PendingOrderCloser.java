package com.strideshop.ordering.application.service;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.LockStockUseCase;
import com.strideshop.inventory.application.port.driving.ReleaseReservationUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.PreviousOrderPaidException;
import com.strideshop.ordering.domain.exception.PreviousOrderPaymentPendingException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderLine;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.payment.application.dto.PaymentClosing;
import com.strideshop.payment.application.port.driving.ClosePaymentUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Đóng một đơn đang chờ tiền sau khi payment đã chắc tiền không thể về ({@code
 * SettlePaymentUseCase} trả {@code CLOSABLE}): trong <b>một</b> transaction, đóng thanh toán, nhả
 * hàng và đổi trạng thái đơn. Bước nào lỗi thì tất cả cùng rollback.
 *
 * <p>Giữa lần hỏi cổng (ngoài transaction) và lúc tới đây, tình hình có thể đã đổi, nên kiểm lại:
 * đơn còn chờ không (webhook vừa ghi {@code PAID}?), thanh toán đóng được không (khách vừa bắt đầu
 * trả?). Ghi chồng cùng lúc thì {@code @Version} của đơn và thanh toán bắt được.
 *
 * <p><b>Khóa theo thứ tự tồn kho → thanh toán → đơn</b>, như {@link OrderPlacer} (REV-06). Khách
 * huỷ đơn chờ ở tab này và đặt lại cùng giỏ ở tab kia: nếu ở đây khóa thanh toán trước, bên đặt lại
 * đang giữ tồn kho và chờ thanh toán, hai bên chờ nhau (deadlock).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PendingOrderCloser {

    private final OrderRepositoryPort orders;
    private final LockStockUseCase lockStock;
    private final ClosePaymentUseCase closePayment;
    private final ReleaseReservationUseCase releaseReservation;
    private final DomainEventPublisher events;

    /** Kết quả một lần đóng. */
    public enum Closing {
        /** Đã đóng thanh toán, nhả hàng, đơn đổi trạng thái. */
        CLOSED,
        /** Đơn vừa được trả tiền (webhook tới trước): không làm gì. */
        PAID,
        /** Đơn đã kết thúc từ trước (lần chạy khác tới trước): không làm gì. */
        ENDED,
        /** Khách vừa bắt đầu trả sau lần hỏi cổng: không làm gì, để lần sau. */
        PAYMENT_OPEN
    }

    /** Hết hạn trả tiền (FR-CHK-04). {@code false} nếu chưa đóng được, lần sau thử lại. */
    @Transactional
    public boolean expire(UUID orderId, Instant now) {
        return close(orderId, order -> order.expire(now)) == Closing.CLOSED;
    }

    /**
     * Khách huỷ đơn còn chờ tiền (ORD-09), sau khi payment đã chắc tiền không thể về. Ghi chú giống
     * lúc huỷ đơn đã bán.
     */
    @Transactional
    public Closing cancel(UUID orderId, Instant now) {
        return close(orderId, order -> order.cancelByCustomer(now));
    }

    /**
     * Bị đơn mới của cùng giỏ thay (BD-09). Chạy trong transaction đặt đơn mới: đơn mới thiếu hàng
     * thì đơn cũ cũng được trả về như trước.
     *
     * @throws PreviousOrderPaidException đơn cũ vừa được trả tiền: giỏ đã mua rồi
     * @throws PreviousOrderPaymentPendingException khách vừa bắt đầu trả đơn cũ: thử lại sau
     */
    @Transactional
    public void supersede(UUID orderId, Instant now) {
        Order order = load(orderId);
        // Bị thay vì chính người đặt vừa đặt đơn mới.
        switch (close(order, o -> o.cancel("superseded by a new order", o.getCustomerId(), now))) {
            case PAID -> throw new PreviousOrderPaidException(order.getNumber().value());
            case PAYMENT_OPEN ->
                    throw new PreviousOrderPaymentPendingException(order.getNumber().value());
            case CLOSED, ENDED -> {
                // ENDED: job đã đóng trước, hàng đã nhả, đặt đơn mới tiếp được.
            }
        }
    }

    private Closing close(UUID orderId, Consumer<Order> transition) {
        return close(load(orderId), transition);
    }

    private Closing close(Order order, Consumer<Order> transition) {
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            log.info(
                    "order.close.skipped number={} status={}",
                    order.getNumber(),
                    order.getStatus());
            return order.getStatus() == OrderStatus.PAID ? Closing.PAID : Closing.ENDED;
        }
        // Trước khi đụng tới thanh toán; bên đặt đơn thay thì đã giữ sẵn khóa này.
        lockStock.lock(order.getLines().stream().map(OrderLine::skuId).toList());
        if (order.getPaymentMethod() == PaymentMethod.CARD) {
            PaymentClosing payment = closePayment.close(order.getId());
            if (payment != PaymentClosing.CLOSED) {
                log.info("order.close.skipped number={}: payment {}", order.getNumber(), payment);
                // PAID: webhook vừa commit sau lúc đọc `order`; đơn đã PAID, bản này đã cũ.
                return payment == PaymentClosing.PAID ? Closing.PAID : Closing.PAYMENT_OPEN;
            }
        }
        releaseReservation.release(order.getId());
        transition.accept(order);
        orders.save(order);
        // Event lấy từ `order` (đối tượng đã đổi trạng thái), không phải bản save trả về.
        events.publishAll(order.pullDomainEvents());
        log.info("order.closed number={} status={}", order.getNumber(), order.getStatus());
        return Closing.CLOSED;
    }

    private Order load(UUID orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("No order " + orderId));
    }
}
