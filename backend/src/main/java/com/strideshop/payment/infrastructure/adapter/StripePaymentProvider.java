package com.strideshop.payment.infrastructure.adapter;

import java.util.List;
import java.util.Locale;

import com.strideshop.payment.application.dto.ProviderAttemptRequest;
import com.strideshop.payment.application.dto.ProviderAttemptView;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.application.port.driven.PaymentProviderPort;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.PaymentProvider;
import com.stripe.StripeClient;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.RefundListParams;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Lần thử là một PaymentIntent của Stripe, qua {@code stripe-java} (M3 plan D-4, ADR-0012). Đây là
 * anticorruption layer: khái niệm của Stripe (PaymentIntent, trạng thái {@code requires_*}) dừng ở
 * file này.
 *
 * <ul>
 *   <li>Số tiền gửi thẳng {@code amountMinor}: Stripe cũng tính theo đơn vị nhỏ nhất, và VND là
 *       tiền không có số lẻ ở cả hai phía (1 = 1 ₫).
 *   <li>Idempotency key của Stripe = {@code <paymentId>-<thứ tự lần thử>}: thư viện tự gửi lại khi
 *       lỗi mạng, hai request song song cũng ra cùng một PaymentIntent.
 *   <li>Hoàn tiền: không ghi số tiền nên Stripe hoàn toàn bộ (BD-16). Hỏi các khoản hoàn đã có
 *       trước khi tạo, nên gọi lại không hoàn lần hai; chỉ khoản {@code succeeded} mới là xong
 *       (REV-08).
 *   <li>Hủy: Stripe từ chối hủy PaymentIntent đã thu tiền hoặc đang xử lý ({@code
 *       payment_intent_unexpected_state}); khi đó đọc lại trạng thái thật để bên gọi biết vì sao.
 *   <li>Metadata {@code orderId}, {@code orderNumber}: tra trên Stripe Dashboard, đối soát.
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
public class StripePaymentProvider implements PaymentProviderPort {

    /** Số khoản hoàn tối đa cho một lần thử trước khi để người đối soát xem. */
    static final int MAX_REFUND_TRIES = 3;

    private final StripeClient stripe;

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.STRIPE;
    }

    @Override
    public ProviderAttemptView createAttempt(ProviderAttemptRequest request) {
        PaymentIntentCreateParams params =
                PaymentIntentCreateParams.builder()
                        .setAmount(request.amount().amountMinor())
                        .setCurrency(
                                request.amount()
                                        .currency()
                                        .getCurrencyCode()
                                        .toLowerCase(Locale.ROOT))
                        .addAllowedPaymentMethodType(
                                PaymentIntentCreateParams.AllowedPaymentMethodType.CARD)
                        .putMetadata("orderId", request.orderId().toString())
                        .putMetadata("orderNumber", request.orderNumber())
                        .build();
        RequestOptions options =
                RequestOptions.builder().setIdempotencyKey(request.idempotencyKey()).build();
        try {
            PaymentIntent intent = stripe.v1().paymentIntents().create(params, options);
            log.info(
                    "payment.intent.created order={} ref={}",
                    request.orderNumber(),
                    intent.getId());
            return toView(intent);
        } catch (StripeException e) {
            throw unavailable("create", request.orderNumber(), e);
        }
    }

    @Override
    public ProviderAttemptView resumeAttempt(String orderNumber, String providerRef) {
        try {
            return toView(stripe.v1().paymentIntents().retrieve(providerRef));
        } catch (StripeException e) {
            throw unavailable("retrieve", orderNumber, e);
        }
    }

    /**
     * Hỏi các khoản hoàn đã có của PaymentIntent trước (REV-08): idempotency key của Stripe chỉ trả
     * lại <b>response cũ</b>, không phải trạng thái hiện tại, và bị xóa sau 24 giờ. Có khoản xong
     * hoặc đang xử lý thì báo nó; mọi khoản đều thất bại thì tạo khoản mới với key mới, tối đa
     * {@link #MAX_REFUND_TRIES} khoản.
     */
    @Override
    public RefundOutcome refund(String orderNumber, String providerRef) {
        try {
            List<Refund> existing =
                    stripe.v1()
                            .refunds()
                            .list(RefundListParams.builder().setPaymentIntent(providerRef).build())
                            .getData();
            RefundOutcome known = outcomeOf(existing);
            if (known != null) {
                return known;
            }
            if (existing.size() >= MAX_REFUND_TRIES) {
                log.error(
                        "payment.refund.gave-up order={} ref={} tries={}: needs reconciliation",
                        orderNumber,
                        providerRef,
                        existing.size());
                return RefundOutcome.FAILED;
            }
            Refund refund = create(orderNumber, providerRef, existing.size());
            log.info(
                    "payment.refund.created order={} ref={} refund={} status={}",
                    orderNumber,
                    providerRef,
                    refund.getId(),
                    refund.getStatus());
            RefundOutcome created = outcomeOf(List.of(refund));
            return created == null ? RefundOutcome.PENDING : created;
        } catch (StripeException e) {
            throw unavailable("refund", orderNumber, e);
        }
    }

    private Refund create(String orderNumber, String providerRef, int previousTries)
            throws StripeException {
        RefundCreateParams params =
                RefundCreateParams.builder()
                        .setPaymentIntent(providerRef)
                        .putMetadata("orderNumber", orderNumber)
                        .build();
        // Lần đầu giữ đúng key cũ, các khoản hoàn đã tạo trước REV-08 vẫn khớp.
        String key = "refund-" + providerRef + (previousTries == 0 ? "" : "-" + previousTries);
        return stripe.v1()
                .refunds()
                .create(params, RequestOptions.builder().setIdempotencyKey(key).build());
    }

    /**
     * Trạng thái gộp của các khoản hoàn: có khoản {@code succeeded} → xong; có khoản {@code
     * pending}/{@code requires_action} → đang xử lý; {@code null} khi chưa có khoản nào còn sống
     * (chưa tạo, hoặc mọi khoản đều {@code failed}/{@code canceled}).
     */
    static RefundOutcome outcomeOf(List<Refund> refunds) {
        boolean pending = false;
        for (Refund refund : refunds) {
            switch (refund.getStatus()) {
                case "succeeded" -> {
                    return RefundOutcome.DONE;
                }
                case "pending", "requires_action" -> pending = true;
                default -> {
                    // failed, canceled: khoản này không hoàn được
                }
            }
        }
        return pending ? RefundOutcome.PENDING : null;
    }

    @Override
    public ProviderPaymentStatus status(String orderNumber, String providerRef) {
        try {
            return status(stripe.v1().paymentIntents().retrieve(providerRef));
        } catch (StripeException e) {
            throw unavailable("status", orderNumber, e);
        }
    }

    @Override
    public ProviderPaymentStatus cancel(String orderNumber, String providerRef) {
        try {
            PaymentIntent intent = stripe.v1().paymentIntents().cancel(providerRef);
            log.info("payment.intent.canceled order={} ref={}", orderNumber, providerRef);
            return status(intent);
        } catch (InvalidRequestException e) {
            // Không ở trạng thái hủy được: vừa thu tiền, đang xử lý, hoặc đã hủy từ trước.
            ProviderPaymentStatus actual = status(orderNumber, providerRef);
            log.info(
                    "payment.intent.cancel.refused order={} ref={} code={} status={}",
                    orderNumber,
                    providerRef,
                    e.getCode(),
                    actual);
            if (actual == ProviderPaymentStatus.OPEN) {
                throw unavailable("cancel", orderNumber, e);
            }
            return actual;
        } catch (StripeException e) {
            throw unavailable("cancel", orderNumber, e);
        }
    }

    /**
     * Trạng thái của Stripe theo việc payment phải làm. {@code requires_capture} (thu tay, không
     * dùng ở đây) coi như đang xử lý: tiền đã giữ trên thẻ thì không hủy.
     */
    static ProviderPaymentStatus status(PaymentIntent intent) {
        return switch (intent.getStatus()) {
            case "succeeded" -> ProviderPaymentStatus.SUCCEEDED;
            case "canceled" -> ProviderPaymentStatus.CANCELED;
            case "processing", "requires_capture" -> ProviderPaymentStatus.PROCESSING;
            default -> ProviderPaymentStatus.OPEN;
        };
    }

    private static ProviderAttemptView toView(PaymentIntent intent) {
        return new ProviderAttemptView(
                PaymentProvider.STRIPE, intent.getId(), intent.getClientSecret());
    }

    private static PaymentProviderUnavailableException unavailable(
            String action, String orderNumber, StripeException e) {
        log.warn(
                "payment.intent.{}.failed order={} status={} code={}",
                action,
                orderNumber,
                e.getStatusCode(),
                e.getCode());
        return new PaymentProviderUnavailableException(orderNumber, e);
    }
}
