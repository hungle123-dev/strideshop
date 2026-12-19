package com.strideshop.payment.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.event.DomainEventPublisher;
import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.application.port.driven.LateRefundsPort;
import com.strideshop.payment.application.port.driven.PaymentRepositoryPort;
import com.strideshop.payment.application.port.driven.ProcessedProviderEventPort;
import com.strideshop.payment.domain.model.AttemptStatus;
import com.strideshop.payment.domain.model.Payment;
import com.strideshop.payment.domain.model.PaymentAttempt;
import com.strideshop.payment.domain.model.PaymentConfirmation;
import com.strideshop.payment.domain.model.PaymentProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Phần ghi DB của thanh toán. Mỗi method public là một transaction ngắn; các service điều phối gọi
 * cổng ở giữa, ngoài transaction (G4.06).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentRecorder {

    private final PaymentRepositoryPort payments;
    private final ProcessedProviderEventPort processedEvents;
    private final LateRefundsPort lateRefunds;
    private final DomainEventPublisher events;
    private final Clock clock;

    /**
     * Ghi lần thử cổng vừa tạo cho đơn {@code orderId}.
     *
     * @return thanh toán còn nhận lần thử không, và lần thử mang {@code providerRef} còn mở không
     */
    @Transactional
    public Recorded recordAttempt(UUID orderId, PaymentProvider provider, String providerRef) {
        Payment payment = byOrder(orderId);
        PaymentAttempt attempt = payment.recordAttempt(provider, providerRef, Instant.now(clock));
        payments.save(payment);
        return new Recorded(payment.isAcceptingAttempts(), attempt.isOpen());
    }

    /**
     * @param accepting {@code false}: thanh toán vừa đóng, bên gọi hủy lần thử ở cổng
     * @param attemptOpen {@code false}: cổng trả lại một lần thử đã ghi và đã kết thúc (idempotency
     *     key tính từ bản thanh toán cũ), bên gọi tạo lại ở vị trí mới
     */
    public record Recorded(boolean accepting, boolean attemptOpen) {}

    /** Cổng xác nhận lần thử {@code providerRef} đã hủy hoặc hết hạn. */
    @Transactional
    public void attemptCanceled(String providerRef) {
        Payment payment = byRef(providerRef);
        payment.attemptCanceled(providerRef, Instant.now(clock));
        payments.save(payment);
        log.info("payment.attempt.canceled order={} ref={}", payment.getOrderNumber(), providerRef);
    }

    /**
     * Cổng báo lần thử {@code providerRef} đã thu tiền: qua sự kiện {@code event} (webhook), hoặc
     * {@code null} khi chính payment hỏi cổng (job hết hạn, đặt đơn thay thế).
     *
     * <p><b>Phần cốt lõi của ORD-06</b>. Thứ tự, trong <b>một</b> transaction:
     *
     * <ol>
     *   <li>Tìm thanh toán theo {@code providerRef}. Không thấy → {@link IllegalStateException}:
     *       webhook trả 500, cổng gửi lại sau. Chưa ghi gì nên không có gì phải hoàn tác.
     *   <li>Thanh toán đang chờ tiền và có {@code event}: {@link
     *       ProcessedProviderEventPort#markProcessed}; {@code false} → đã xử lý. Đây là chỗ hai lần
     *       gửi đồng thời xếp hàng: lần sau chờ lần trước commit rồi mới nhận {@code false}. Thanh
     *       toán đã hết nhận thì <b>không</b> ghi dedupe: nếu hoàn tiền lỗi, lần gửi lại vẫn phải
     *       đi tới bước hoàn; trạng thái {@code REFUNDED} của lần thử chặn hoàn hai lần.
     *   <li>{@link Payment#confirm}. {@code PAID} → lưu, phát {@code PaymentSucceededEvent}:
     *       ordering nghe đồng bộ, đơn {@code PAID} và trừ kho ngay trong transaction này. {@code
     *       REFUND_REQUIRED} → ghi nợ hoàn ({@link LateRefundsPort}, REV-08): hoàn ở cổng lỗi bao
     *       lâu thì job hoàn tiền vẫn còn thấy, không trông vào cổng gửi lại webhook.
     * </ol>
     *
     * <p>Bước nào ném lỗi thì cả transaction rollback, kể cả dòng dedupe: cổng gửi lại thì xử lý
     * lại từ đầu. Job hết hạn đóng đơn cùng lúc → optimistic lock ở bước lưu → rollback, lần gửi
     * lại đi nhánh hoàn tiền.
     */
    @Transactional
    public PaymentConfirmation confirm(String providerRef, ProviderEventCommand event) {
        Instant now = Instant.now(clock);
        Payment payment = byRef(providerRef);
        if (event != null
                && payment.isAcceptingAttempts()
                && !processedEvents.markProcessed(event.eventId(), event.eventType(), now)) {
            log.info(
                    "payment.event.duplicate event={} order={}",
                    event.eventId(),
                    payment.getOrderNumber());
            return PaymentConfirmation.ALREADY_CONFIRMED;
        }
        PaymentConfirmation confirmation = payment.confirm(providerRef, now);
        if (confirmation != PaymentConfirmation.ALREADY_CONFIRMED) {
            payments.save(payment);
        }
        if (confirmation == PaymentConfirmation.REFUND_REQUIRED) {
            lateRefunds.owe(providerRef, now);
        }
        // Event lấy từ `payment` (đối tượng đã gọi confirm), không phải bản save trả về.
        events.publishAll(payment.pullDomainEvents());
        log.info(
                "payment.confirmed order={} ref={} result={} via={}",
                payment.getOrderNumber(),
                providerRef,
                confirmation,
                event == null ? "poll" : event.eventId());
        return confirmation;
    }

    /**
     * Cổng đã hoàn toàn bộ tiền của lần thử {@code providerRef}: hết nợ hoàn (nếu là tiền về muộn).
     * Đã ghi hoàn rồi thì thôi.
     */
    @Transactional
    public void refunded(String providerRef) {
        lateRefunds.settle(providerRef);
        Payment payment = byRef(providerRef);
        boolean done =
                payment.findAttempt(providerRef)
                        .map(attempt -> attempt.getStatus() == AttemptStatus.REFUNDED)
                        .orElse(false);
        if (done) {
            return;
        }
        payment.refunded(providerRef, Instant.now(clock));
        payments.save(payment);
        log.warn(
                "payment.refunded order={} ref={} status={}",
                payment.getOrderNumber(),
                providerRef,
                payment.getStatus());
    }

    private Payment byOrder(UUID orderId) {
        return payments.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalStateException("No payment for order " + orderId));
    }

    private Payment byRef(String providerRef) {
        return payments.findByProviderRef(providerRef)
                .orElseThrow(() -> new IllegalStateException("No payment attempt " + providerRef));
    }
}
