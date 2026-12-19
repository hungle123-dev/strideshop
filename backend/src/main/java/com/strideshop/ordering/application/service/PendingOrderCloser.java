package com.strideshop.ordering.application.service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.cart.application.port.driving.RestoreCartItemsUseCase;
import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.LockStockUseCase;
import com.strideshop.inventory.application.port.driving.ReleaseReservationUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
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
 * hàng, đổi trạng thái đơn và đưa hàng về lại giỏ (REV-07, B-7). Bước nào lỗi thì tất cả cùng
 * rollback.
 *
 * <p>Đưa hàng về giỏ nằm trong transaction chứ không qua outbox: khách bấm "Đổi cách thanh toán"
 * thì checkout mở ngay sau đó phải thấy hàng. Đơn ở đây luôn là đơn chưa từng trả tiền; đơn đã trả
 * rồi hủy thì không về giỏ (khách đã mua xong rồi đổi ý).
 *
 * <p>Giữa lần hỏi cổng (ngoài transaction) và lúc tới đây, tình hình có thể đã đổi, nên kiểm lại:
 * đơn còn chờ không (webhook vừa ghi {@code PAID}?), thanh toán đóng được không (khách vừa bắt đầu
 * trả?). Ghi chồng cùng lúc thì {@code @Version} của đơn và thanh toán bắt được.
 *
 * <p><b>Khóa theo thứ tự tồn kho → thanh toán → đơn → giỏ</b>, như {@link PlaceOrderService} (tồn
 * kho → … → giỏ): mọi đường chạm cả kho lẫn giỏ khóa cùng một thứ tự nên không chờ chéo nhau.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PendingOrderCloser {

    private final OrderRepositoryPort orders;
    private final LockStockUseCase lockStock;
    private final ClosePaymentUseCase closePayment;
    private final ReleaseReservationUseCase releaseReservation;
    private final RestoreCartItemsUseCase cartItems;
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
        // Trước khi đụng tới thanh toán (thứ tự khóa ở đầu file).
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
        cartItems.restore(
                order.getNumber().value(),
                order.getCustomerId(),
                order.getCartId(),
                quantitiesOf(order));
        // Event lấy từ `order` (đối tượng đã đổi trạng thái), không phải bản save trả về.
        events.publishAll(order.pullDomainEvents());
        log.info("order.closed number={} status={}", order.getNumber(), order.getStatus());
        return Closing.CLOSED;
    }

    private static Map<UUID, Integer> quantitiesOf(Order order) {
        return order.getLines().stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                OrderLine::skuId, OrderLine::quantity, Integer::sum));
    }

    private Order load(UUID orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("No order " + orderId));
    }
}
