package com.strideshop.ordering.application.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.RestockReservationUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.domain.exception.PaymentNotSettledException;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.payment.application.port.driving.RequestRefundUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Huỷ một đơn đã bán ({@code PAID}, {@code CONFIRMED_COD}) trong <b>một</b> transaction (ORD-09, M4
 * plan D-8, D-9, ADR-0013). <b>Phần cốt lõi</b>; thứ tự các bước:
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

    static final String NOTE = "cancelled by customer";

    private final OrderRepositoryPort orders;
    private final RestockReservationUseCase restock;
    private final RequestRefundUseCase requestRefund;
    private final DomainEventPublisher events;

    /**
     * @return {@code true} nếu đơn đã trả tiền: bên gọi phải nhờ payment hoàn tiền sau commit
     */
    @Transactional
    public boolean cancel(UUID orderId, Instant now) {
        Order order =
                orders.findById(orderId)
                        .orElseThrow(() -> new IllegalStateException("No order " + orderId));
        if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            // Tiền chưa chốt: chỉ PendingOrderCloser được đóng đơn này, sau khi hỏi cổng.
            throw new PaymentNotSettledException(order.getNumber().value());
        }
        order.cancel(NOTE, now);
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
