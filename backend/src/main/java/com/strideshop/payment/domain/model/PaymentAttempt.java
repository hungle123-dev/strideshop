package com.strideshop.payment.domain.model;

import java.time.Instant;
import java.util.UUID;

import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.payment.domain.exception.InvalidPaymentTransitionException;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một lần khách trả ở cổng: một PaymentIntent của Stripe, sau này một mã QR của MoMo. Thuộc
 * aggregate {@link Payment}; chỉ đổi qua {@code Payment}.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentAttempt {

    private UUID id;

    /** Thứ tự trong {@link Payment}, từ 1: một phần idempotency key gửi cổng. */
    private int position;

    private PaymentProvider provider;

    /** Id ở cổng, ví dụ {@code pi_3Q...}; webhook tìm lại lần thử theo id này. */
    private String providerRef;

    private AttemptStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    @Builder
    private static PaymentAttempt rehydrate(
            UUID id,
            int position,
            PaymentProvider provider,
            String providerRef,
            AttemptStatus status,
            Instant createdAt,
            Instant updatedAt) {
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.id = id;
        attempt.position = position;
        attempt.provider = provider;
        attempt.providerRef = providerRef;
        attempt.status = status;
        attempt.createdAt = createdAt;
        attempt.updatedAt = updatedAt;
        return attempt;
    }

    static PaymentAttempt open(
            int position, PaymentProvider provider, String providerRef, Instant now) {
        Preconditions.requireNonNull(provider, "provider");
        String ref = Preconditions.requireNotBlank(providerRef, "providerRef").strip();
        Preconditions.requireNonNull(now, "now");
        return PaymentAttempt.builder()
                .id(UUID.randomUUID())
                .position(position)
                .provider(provider)
                .providerRef(ref)
                .status(AttemptStatus.OPEN)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    public boolean isOpen() {
        return status == AttemptStatus.OPEN;
    }

    boolean hasRef(String ref) {
        return providerRef.equals(ref);
    }

    void succeed(Instant now) {
        transitionTo(AttemptStatus.OPEN, AttemptStatus.SUCCEEDED, now);
    }

    /** Cổng xác nhận đã hủy. Đã hủy rồi thì thôi: hai lần hỏi cổng có thể cùng thấy đã hủy. */
    void cancel(Instant now) {
        if (status == AttemptStatus.CANCELED) {
            return;
        }
        transitionTo(AttemptStatus.OPEN, AttemptStatus.CANCELED, now);
    }

    void refund(Instant now) {
        transitionTo(AttemptStatus.SUCCEEDED, AttemptStatus.REFUNDED, now);
    }

    private void transitionTo(AttemptStatus required, AttemptStatus target, Instant now) {
        Preconditions.requireNonNull(now, "now");
        if (status != required) {
            throw new InvalidPaymentTransitionException("attempt " + providerRef, status, target);
        }
        status = target;
        updatedAt = now;
    }
}
