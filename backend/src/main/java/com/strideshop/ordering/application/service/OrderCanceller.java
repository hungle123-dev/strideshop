package com.strideshop.ordering.application.service;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.RestockReservationUseCase;
import com.strideshop.ordering.application.dto.TransitionOrderCommand;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.PaymentNotSettledException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.payment.application.port.driving.RequestRefundUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Huỷ một đơn đã bán trong <b>một</b> transaction (ORD-09, M4 plan D-8, D-9, ADR-0013): khách huỷ
 * đơn {@code PAID}, {@code CONFIRMED_COD}; staff huỷ thêm được đơn {@code PROCESSING} và đơn {@code
 * SHIPPED} đã về lại kho (ORD-10, BD-17). <b>Phần cốt lõi</b>; thứ tự các bước:
 *
 * <ol>
 *   <li>Đọc đơn <b>trong</b> transaction này: bản đọc trước đó (để kiểm quyền) có thể đã cũ, và chỉ
 *       bản đọc ở đây mới mang đúng {@code version} để bắt ghi chồng.
 *   <li>{@link Order#cancel}: trạng thái không huỷ được (đã xử lý, đã huỷ) → 409, chưa ghi gì.
 *   <li>Lưu đơn, flush ngay. Từ đây dòng đơn bị khóa tới hết transaction: lần huỷ thứ hai, hay nhân
 *       viên chuyển đơn sang xử lý, chờ ở đây rồi lỗi optimistic lock (409) và không làm gì. Đơn là
 *       thứ được khóa <b>đầu tiên</b>, nên bên thua dừng trước khi đụng tới kho hay tiền.
 *   <li>Nhập lại kho: lượt giữ {@code COMMITTED → RETURNED}, cộng {@code on_hand}, khóa SKU theo
 *       thứ tự như mọi thao tác kho khác.
 *   <li>Đơn đã trả: ghi nợ hoàn tiền ở payment. <b>Không</b> gọi cổng ở đây: nếu gọi rồi
 *       transaction rollback, tiền đã hoàn mà đơn chưa huỷ; và chờ mạng trong lúc giữ connection là
 *       cách làm treo pool (REV-03).
 * </ol>
 *
 * Bước nào lỗi thì cả bốn cùng rollback: không có đơn huỷ mà kho chưa cộng, hay kho cộng mà không
 * nợ hoàn. Bên gọi hoàn tiền <b>sau</b> commit.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class OrderCanceller {

    private final OrderRepositoryPort orders;
    private final RestockReservationUseCase restock;
    private final RequestRefundUseCase requestRefund;
    private final DomainEventPublisher events;

    /**
     * Khách huỷ đơn của mình: chỉ khi đơn chưa vào kho xử lý ({@link Order#cancelByCustomer}).
     *
     * @return {@code true} nếu đơn đã trả tiền: bên gọi phải nhờ payment hoàn tiền sau commit
     */
    @Transactional
    public boolean cancelForCustomer(UUID orderId, Instant now) {
        return cancel(orderId, order -> order.cancelByCustomer(now));
    }

    /**
     * Staff huỷ đơn, kể cả đơn đang xử lý hay đã về lại kho sau khi giao thất bại (ORD-10).
     *
     * @param command lý do và tài khoản staff ghi vào lịch sử đơn; đơn không còn ở {@code from} thì
     *     409, chưa ghi gì
     * @return {@code true} nếu đơn đã trả tiền: bên gọi phải nhờ payment hoàn tiền sau commit
     */
    @Transactional
    public boolean cancelForStaff(UUID orderId, TransitionOrderCommand command, Instant now) {
        return cancel(
                orderId,
                order -> {
                    command.requireStillAt(order.getStatus());
                    order.cancel(command.reason(), command.staffId(), now);
                });
    }

    /** Chạy trong transaction của method public gọi nó. */
    private boolean cancel(UUID orderId, Consumer<Order> cancellation) {
        Order order =
                orders.findById(orderId)
                        .orElseThrow(() -> new IllegalStateException("No order " + orderId));
        if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            // Tiền chưa chốt: chỉ PendingOrderCloser được đóng đơn này, sau khi hỏi cổng.
            throw new PaymentNotSettledException(order.getNumber().value());
        }
        cancellation.accept(order);
        orders.save(order);
        restock.restock(orderId);
        boolean refund = order.isRefundRequired();
        if (refund) {
            requestRefund.requestRefund(orderId);
        }
        // Event lấy từ `order` (đối tượng đã gọi cancel), không phải bản save trả về.
        events.publishAll(order.pullDomainEvents());
        log.info("order.cancelled number={} refund={}", order.getNumber(), refund);
        return refund;
    }
}
