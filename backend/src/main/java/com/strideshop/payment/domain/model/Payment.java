package com.strideshop.payment.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.payment.domain.event.PaymentSucceededEvent;
import com.strideshop.payment.domain.exception.InvalidPaymentTransitionException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Thanh toán của một đơn trả trực tuyến (ADR-0012, docs/03 §2.5). Tạo cùng lúc đặt đơn; mỗi lần
 * khách trả ở cổng là một {@link PaymentAttempt}.
 *
 * <p>Bất biến:
 *
 * <ul>
 *   <li>Tối đa một lần thử làm thanh toán {@code PAID} ({@link #paidRef}).
 *   <li>Chỉ {@code CLOSED} khi không còn lần thử {@code OPEN}: đơn chỉ kết thúc khi tiền không thể
 *       về (BD-10).
 *   <li>Lần thử nào cổng đã tạo cũng được ghi, kể cả khi thanh toán đã hết nhận: tiền về cho nó thì
 *       hoàn (BD-11), không có {@code providerRef} lạ.
 *   <li>Mỗi lần thử hoàn tối đa một lần, luôn toàn bộ (BD-16).
 *   <li>Chỉ thanh toán đã trả mới được yêu cầu hoàn ({@link #refundRequestedAt}); còn nợ hoàn khi
 *       vẫn {@code PAID} (ADR-0013).
 * </ul>
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends AggregateRoot<UUID> {

    private UUID id;
    private UUID orderId;

    /** Mã đơn, gửi cổng làm metadata và dùng khi đối soát; không tra ngược sang ordering. */
    private String orderNumber;

    private Money amount;
    private PaymentStatus status;

    /** {@code providerRef} của lần thử đã trả cho đơn; {@code null} khi chưa trả. */
    private String paidRef;

    /**
     * Đơn đã trả bị huỷ, phải hoàn tiền (ORD-09, ADR-0013): ghi cùng transaction huỷ đơn, cổng được
     * gọi sau commit. {@code null} khi không ai yêu cầu hoàn.
     */
    private Instant refundRequestedAt;

    private List<PaymentAttempt> attempts = new ArrayList<>();
    private Instant createdAt;
    private Instant updatedAt;

    @Builder
    private static Payment rehydrate(
            UUID id,
            UUID orderId,
            String orderNumber,
            Money amount,
            PaymentStatus status,
            String paidRef,
            Instant refundRequestedAt,
            List<PaymentAttempt> attempts,
            Instant createdAt,
            Instant updatedAt) {
        Payment payment = new Payment();
        payment.id = id;
        payment.orderId = orderId;
        payment.orderNumber = orderNumber;
        payment.amount = amount;
        payment.status = status;
        payment.paidRef = paidRef;
        payment.refundRequestedAt = refundRequestedAt;
        payment.attempts = attempts == null ? new ArrayList<>() : new ArrayList<>(attempts);
        payment.createdAt = createdAt;
        payment.updatedAt = updatedAt;
        return payment;
    }

    /** Đơn trả trực tuyến vừa được đặt: chờ tiền. */
    public static Payment open(UUID orderId, String orderNumber, Money amount, Instant now) {
        Preconditions.requireNonNull(orderId, "orderId");
        String number = Preconditions.requireNotBlank(orderNumber, "orderNumber").strip();
        Preconditions.requireNonNull(amount, "amount");
        Preconditions.requireNonNull(now, "now");
        if (amount.amountMinor() <= 0) {
            throw new IllegalArgumentException("amount must be positive: " + amount);
        }
        return Payment.builder()
                .id(UUID.randomUUID())
                .orderId(orderId)
                .orderNumber(number)
                .amount(amount)
                .status(PaymentStatus.AWAITING)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    public boolean isAcceptingAttempts() {
        return status == PaymentStatus.AWAITING;
    }

    /** Lần thử còn chờ khách trả, mới nhất trước. */
    public List<PaymentAttempt> openAttempts() {
        return attempts.stream()
                .filter(PaymentAttempt::isOpen)
                .sorted((a, b) -> Integer.compare(b.getPosition(), a.getPosition()))
                .toList();
    }

    /** Thứ tự cho lần thử kế tiếp: bên gọi dùng làm idempotency key khi nhờ cổng tạo. */
    public int nextAttemptPosition() {
        return attempts.size() + 1;
    }

    public Optional<PaymentAttempt> findAttempt(String providerRef) {
        return attempts.stream().filter(attempt -> attempt.hasRef(providerRef)).findFirst();
    }

    public List<PaymentAttempt> getAttempts() {
        return Collections.unmodifiableList(attempts);
    }

    /**
     * Ghi lần thử cổng vừa tạo. Cùng {@code providerRef} (hai request song song ra cùng một lần thử
     * nhờ idempotency key) thì trả lại lần thử đã ghi. Ghi cả khi thanh toán đã hết nhận; bên gọi
     * xem {@link #isAcceptingAttempts()} rồi hủy ở cổng.
     */
    public PaymentAttempt recordAttempt(PaymentProvider provider, String providerRef, Instant now) {
        Optional<PaymentAttempt> existing = findAttempt(providerRef);
        if (existing.isPresent()) {
            return existing.get();
        }
        PaymentAttempt attempt =
                PaymentAttempt.open(nextAttemptPosition(), provider, providerRef, now);
        attempts.add(attempt);
        updatedAt = now;
        return attempt;
    }

    /** Cổng xác nhận lần thử đã hủy hoặc hết hạn: tiền không thể về cho nó nữa. */
    public void attemptCanceled(String providerRef, Instant now) {
        attempt(providerRef).cancel(now);
        updatedAt = now;
    }

    /**
     * Cổng báo đã thu tiền cho lần thử {@code providerRef} (webhook, hoặc hỏi cổng khi hết hạn).
     *
     * <ul>
     *   <li>Đang chờ tiền: lần thử {@code SUCCEEDED}, thanh toán {@code PAID}, ghi {@link
     *       PaymentSucceededEvent} để ordering chuyển đơn {@code PAID} trong cùng transaction.
     *   <li>Đã ghi nhận lần thử này, hoặc nó đã được hoàn: không làm gì.
     *   <li>Đã hết nhận (đơn kết thúc, hoặc đã trả bằng lần thử khác): tiền này phải hoàn (BD-11).
     * </ul>
     */
    public PaymentConfirmation confirm(String providerRef, Instant now) {
        PaymentAttempt attempt = attempt(providerRef);
        if (attempt.hasRef(paidRef) || attempt.getStatus() == AttemptStatus.REFUNDED) {
            return PaymentConfirmation.ALREADY_CONFIRMED;
        }
        if (attempt.isOpen()) {
            attempt.succeed(now);
        } else if (attempt.getStatus() != AttemptStatus.SUCCEEDED) {
            // CANCELED: cổng đã hứa lần thử này không thu được tiền nữa
            throw new InvalidPaymentTransitionException(
                    "attempt " + providerRef, attempt.getStatus(), AttemptStatus.SUCCEEDED);
        }
        updatedAt = now;
        if (status != PaymentStatus.AWAITING) {
            return PaymentConfirmation.REFUND_REQUIRED;
        }
        status = PaymentStatus.PAID;
        paidRef = attempt.getProviderRef();
        registerEvent(PaymentSucceededEvent.of(id, orderId, paidRef, now));
        return PaymentConfirmation.PAID;
    }

    /** Đóng được khi đang chờ tiền mà không còn lần thử nào mở (BD-10). */
    public boolean canClose() {
        return status == PaymentStatus.AWAITING && openAttempts().isEmpty();
    }

    /** Đơn kết thúc trước khi trả (hết hạn, bị thay): không nhận lần thử mới nữa. */
    public void close(Instant now) {
        Preconditions.requireNonNull(now, "now");
        if (status != PaymentStatus.AWAITING) {
            throw new InvalidPaymentTransitionException("payment", status, PaymentStatus.CLOSED);
        }
        if (!openAttempts().isEmpty()) {
            throw new IllegalStateException(
                    "Payment of " + orderNumber + " still has an open attempt");
        }
        status = PaymentStatus.CLOSED;
        updatedAt = now;
    }

    /**
     * Đơn đã trả bị huỷ: ghi lại là phải hoàn tiền (M4 plan D-8). Chỉ ghi, chưa gọi cổng: bên gọi
     * đang ở trong transaction huỷ đơn. Đã yêu cầu rồi thì giữ nguyên thời điểm đầu.
     */
    public void requestRefund(Instant now) {
        Preconditions.requireNonNull(now, "now");
        if (status != PaymentStatus.PAID) {
            throw new InvalidPaymentTransitionException("payment", status, PaymentStatus.REFUNDED);
        }
        if (refundRequestedAt == null) {
            refundRequestedAt = now;
            updatedAt = now;
        }
    }

    /** Đã yêu cầu hoàn mà cổng chưa hoàn xong. */
    public boolean isRefundPending() {
        return status == PaymentStatus.PAID && refundRequestedAt != null;
    }

    /**
     * Cổng đã hoàn toàn bộ tiền của lần thử {@code providerRef}. Là lần thử đã trả cho đơn thì
     * thanh toán thành {@code REFUNDED}; tiền về muộn thì thanh toán giữ {@code CLOSED}.
     */
    public void refunded(String providerRef, Instant now) {
        PaymentAttempt attempt = attempt(providerRef);
        attempt.refund(now);
        if (attempt.hasRef(paidRef)) {
            if (status != PaymentStatus.PAID) {
                throw new InvalidPaymentTransitionException(
                        "payment", status, PaymentStatus.REFUNDED);
            }
            status = PaymentStatus.REFUNDED;
        }
        updatedAt = now;
    }

    private PaymentAttempt attempt(String providerRef) {
        return findAttempt(providerRef)
                .orElseThrow(
                        () ->
                                new IllegalArgumentException(
                                        "No attempt " + providerRef + " in payment " + id));
    }
}
