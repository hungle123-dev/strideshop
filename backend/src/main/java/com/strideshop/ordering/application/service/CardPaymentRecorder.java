package com.strideshop.ordering.application.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.inventory.application.port.driving.CommitReservationUseCase;
import com.strideshop.ordering.application.port.driven.OrderRepositoryPort;
import com.strideshop.ordering.application.port.driven.PaymentRepositoryPort;
import com.strideshop.ordering.application.port.driven.ProcessedWebhookEventPort;
import com.strideshop.ordering.domain.model.Order;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.Payment;
import com.strideshop.ordering.domain.model.PaymentStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Phần ghi DB khi cổng báo đã thu tiền (ORD-06; FR-CHK-07, FR-CHK-08, BD-11). Mỗi method public là
 * một transaction; {@link HandlePaymentEventService} gọi cổng thanh toán ở giữa, ngoài transaction.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CardPaymentRecorder {

    private final PaymentRepositoryPort payments;
    private final OrderRepositoryPort orders;
    private final ProcessedWebhookEventPort processedEvents;
    private final CommitReservationUseCase commitReservation;
    private final DomainEventPublisher events;
    private final Clock clock;

    /** Kết quả của {@link #confirm}: bên gọi còn phải làm gì. */
    public enum Outcome {
        /** Vừa chuyển đơn sang {@code PAID} và trừ kho. */
        PAID,
        /** Không còn gì để làm: sự kiện đã xử lý, hoặc đơn đã {@code PAID}, hoặc đã hoàn tiền. */
        ALREADY_PROCESSED,
        /**
         * Tiền về cho đơn đã kết thúc (BD-11): phải hoàn qua cổng rồi gọi {@link #recordRefund}.
         */
        REFUND_REQUIRED
    }

    public record PaymentConfirmation(Outcome outcome, OrderNumber orderNumber) {}

    /**
     * Cổng báo PaymentIntent {@code providerRef} đã thu tiền, qua sự kiện {@code eventId}.
     *
     * <p><b>Phần cốt lõi của ORD-06 — chủ dự án tự viết</b> (M3 plan §7, docs/13 §6). Thứ tự, tất
     * cả trong <b>một</b> transaction:
     *
     * <ol>
     *   <li>Tìm {@link Payment} theo {@code providerRef}, rồi {@link Order} của nó. Không thấy →
     *       ném {@link IllegalStateException}: webhook trả 500, cổng gửi lại sau (sự kiện tới trước
     *       khi đơn kịp commit). Chưa ghi gì nên không có gì phải hoàn tác.
     *   <li>Đơn {@code EXPIRED}/{@code CANCELLED} (tiền về muộn, ADR-0010): <b>không</b> ghi gì.
     *       Payment đã {@code REFUNDED} → {@code ALREADY_PROCESSED}; chưa → {@code
     *       REFUND_REQUIRED}. Không ghi dedupe ở nhánh này: nếu hoàn tiền lỗi, lần gửi lại vẫn phải
     *       đi tới bước hoàn; trạng thái {@code REFUNDED} của Payment là thứ chặn hoàn hai lần.
     *   <li>{@link ProcessedWebhookEventPort#markProcessed}: {@code false} → {@code
     *       ALREADY_PROCESSED}. Đây là chỗ hai lần gửi đồng thời xếp hàng: lần sau chờ lần trước
     *       commit rồi mới nhận {@code false}.
     *   <li>Đơn không còn {@code PENDING_PAYMENT} (job ORD-07 đã hỏi cổng và đánh dấu {@code PAID}
     *       trước) → {@code ALREADY_PROCESSED}, dòng dedupe vẫn được ghi.
     *   <li>{@code payment.markSucceeded}, {@code order.markPaid}, {@code commitReservation.commit}
     *       (trừ {@code on_hand} và {@code reserved}), lưu payment, lưu đơn.
     *   <li>Phát {@code order.pullDomainEvents()} (lấy từ đối tượng đã gọi {@code markPaid}, không
     *       phải bản {@code save} trả về): {@code OrderPaidEvent} → sau commit xóa giỏ, gửi xác
     *       nhận.
     * </ol>
     *
     * <p>Bước nào ném lỗi thì cả transaction rollback, kể cả dòng dedupe: cổng gửi lại thì xử lý
     * lại từ đầu. Job hết hạn đổi đơn cùng lúc → optimistic lock ở bước lưu → rollback, lần gửi lại
     * đi nhánh tiền về muộn.
     */
    @Transactional
    public PaymentConfirmation confirm(String eventId, String eventType, String providerRef) {
        Instant now = Instant.now(clock);
        Payment payment =
                payments.findByProviderRef(providerRef)
                        .orElseThrow(
                                () -> new IllegalStateException("No payment for " + providerRef));
        Order order =
                orders.findById(payment.getOrderId())
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "No order " + payment.getOrderId()));

        if (order.getStatus() == OrderStatus.EXPIRED
                || order.getStatus() == OrderStatus.CANCELLED) {
            return new PaymentConfirmation(
                    payment.getStatus() == PaymentStatus.REFUNDED
                            ? Outcome.ALREADY_PROCESSED
                            : Outcome.REFUND_REQUIRED,
                    order.getNumber());
        }

        if (!processedEvents.markProcessed(eventId, eventType, now)) {
            log.info("payment.event.duplicate event={} order={}", eventId, order.getNumber());
            return new PaymentConfirmation(Outcome.ALREADY_PROCESSED, order.getNumber());
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            log.info(
                    "payment.event.ignored event={} order={} status={}",
                    eventId,
                    order.getNumber(),
                    order.getStatus());
            return new PaymentConfirmation(Outcome.ALREADY_PROCESSED, order.getNumber());
        }

        payment.markSucceeded(now);
        order.markPaid(providerRef, now);
        commitReservation.commit(order.getId());
        payments.save(payment);
        orders.save(order);
        events.publishAll(order.pullDomainEvents());

        log.info("order.paid number={} ref={} event={}", order.getNumber(), providerRef, eventId);
        return new PaymentConfirmation(Outcome.PAID, order.getNumber());
    }

    /**
     * Cổng đã hoàn xong tiền về muộn của {@code providerRef}: Payment sang {@code REFUNDED}
     * (BD-11). Đơn giữ nguyên trạng thái. Gọi lại khi đã {@code REFUNDED} thì thôi.
     */
    @Transactional
    public void recordRefund(String providerRef) {
        Instant now = Instant.now(clock);
        Payment payment =
                payments.findByProviderRef(providerRef)
                        .orElseThrow(
                                () -> new IllegalStateException("No payment for " + providerRef));
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return;
        }
        // Tiền đã về rồi mới hoàn: đi đúng vòng đời PENDING → SUCCEEDED → REFUNDED (docs/03 §4.2).
        if (payment.getStatus() == PaymentStatus.PENDING) {
            payment.markSucceeded(now);
        }
        payment.markRefunded(now);
        payments.save(payment);
        log.warn("payment.late.refunded ref={} orderId={}", providerRef, payment.getOrderId());
    }
}
