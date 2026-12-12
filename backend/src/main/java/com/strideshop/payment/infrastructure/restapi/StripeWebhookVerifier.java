package com.strideshop.payment.infrastructure.restapi;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.domain.exception.InvalidWebhookSignatureException;
import com.strideshop.payment.infrastructure.config.PaymentProperties;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import com.stripe.net.Webhook;

import lombok.extern.slf4j.Slf4j;

/**
 * Đọc webhook Stripe (ORD-06, FR-CHK-07): kiểm chữ ký trước, rồi mới tin nội dung.
 *
 * <p>Chữ ký: Stripe tính HMAC-SHA256 của {@code "<timestamp>.<body gốc>"} bằng webhook secret, gửi
 * trong {@code Stripe-Signature: t=<timestamp>,v1=<hex>}. Ai không có secret thì không làm ra được
 * chữ ký đúng; timestamp quá {@code webhookTolerance} bị từ chối để gói tin cũ không gửi lại được.
 * Phải kiểm trên <b>đúng chuỗi body nhận được</b>: parse JSON rồi in lại là chữ ký lệch.
 *
 * <p>Chỉ hai loại sự kiện thành command; loại khác (Stripe gửi theo cấu hình endpoint) bỏ qua.
 */
@Slf4j
@Component
public class StripeWebhookVerifier {

    static final String SUCCEEDED = "payment_intent.succeeded";
    static final String FAILED = "payment_intent.payment_failed";

    private final String secret;
    private final long toleranceSeconds;

    public StripeWebhookVerifier(PaymentProperties properties) {
        PaymentProperties.Stripe stripe = properties.getStripe();
        this.secret = stripe.getWebhookSecret();
        this.toleranceSeconds = stripe.getWebhookTolerance().toSeconds();
        if (secret == null || secret.isBlank()) {
            log.warn("payment.webhook: STRIPE_WEBHOOK_SECRET is not set, webhooks are rejected");
        }
    }

    /**
     * @return command cho sự kiện payment cần xử lý; rỗng cho loại sự kiện khác
     * @throws InvalidWebhookSignatureException chưa cấu hình secret, thiếu header, chữ ký sai hoặc
     *     quá hạn
     */
    public Optional<ProviderEventCommand> verify(String payload, String signatureHeader) {
        if (secret == null || secret.isBlank()) {
            throw new InvalidWebhookSignatureException("webhook secret is not configured");
        }
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new InvalidWebhookSignatureException("missing Stripe-Signature header");
        }
        Event event;
        try {
            event = Webhook.constructEvent(payload, signatureHeader, secret, toleranceSeconds);
        } catch (SignatureVerificationException e) {
            log.warn("payment.webhook.rejected reason={}", e.getMessage());
            throw new InvalidWebhookSignatureException("signature does not match");
        } catch (RuntimeException e) {
            // chữ ký đúng nhưng body không phải JSON sự kiện: chỉ có thể do lỗi phía gửi
            throw new InvalidWebhookSignatureException("payload is not a Stripe event");
        }

        ProviderEventCommand.Kind kind =
                switch (event.getType()) {
                    case SUCCEEDED -> ProviderEventCommand.Kind.SUCCEEDED;
                    case FAILED -> ProviderEventCommand.Kind.FAILED;
                    default -> null;
                };
        if (kind == null) {
            log.debug("payment.webhook.ignored type={} event={}", event.getType(), event.getId());
            return Optional.empty();
        }
        PaymentIntent intent = paymentIntent(event);
        String failureCode =
                intent.getLastPaymentError() == null
                        ? null
                        : intent.getLastPaymentError().getCode();
        return Optional.of(
                new ProviderEventCommand(
                        event.getId(), event.getType(), kind, intent.getId(), failureCode));
    }

    /**
     * {@code getObject()} rỗng khi API version của sự kiện khác version thư viện đang ghim, và ném
     * lỗi khi sự kiện không có {@code api_version}. Hai trường cần dùng ({@code id}, {@code
     * last_payment_error.code}) không đổi giữa các version nên khi đó đọc bằng {@code
     * deserializeUnsafe()}.
     */
    private static PaymentIntent paymentIntent(Event event) {
        EventDataObjectDeserializer data = event.getDataObjectDeserializer();
        try {
            StripeObject object = matchingVersion(data);
            if (object == null) {
                object = data.deserializeUnsafe();
            }
            return (PaymentIntent) object;
        } catch (EventDataObjectDeserializationException | RuntimeException e) {
            throw new InvalidWebhookSignatureException("event data is not a PaymentIntent");
        }
    }

    private static StripeObject matchingVersion(EventDataObjectDeserializer data) {
        try {
            return data.getObject().orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
