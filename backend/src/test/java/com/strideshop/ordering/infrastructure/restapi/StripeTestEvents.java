package com.strideshop.ordering.infrastructure.restapi;

import com.stripe.Stripe;
import com.stripe.net.Webhook;

/**
 * Webhook Stripe dựng tay cho test: body sự kiện và header {@code Stripe-Signature} ký bằng một
 * secret test, đúng cách Stripe ký ({@code v1} = HMAC-SHA256 của {@code "<t>.<body>"}).
 */
final class StripeTestEvents {

    static final String SECRET = "whsec_test_strideshop";

    private StripeTestEvents() {}

    static String succeeded(String eventId, String paymentIntentId) {
        return event(eventId, "payment_intent.succeeded", paymentIntent(paymentIntentId, null));
    }

    static String failed(String eventId, String paymentIntentId, String code) {
        return event(
                eventId, "payment_intent.payment_failed", paymentIntent(paymentIntentId, code));
    }

    static String event(String eventId, String type, String dataObject) {
        return event(eventId, type, dataObject, Stripe.API_VERSION);
    }

    static String event(String eventId, String type, String dataObject, String apiVersion) {
        return """
        {"id": "%s", "object": "event", "api_version": "%s", "created": 1765530000,
         "livemode": false, "type": "%s", "data": {"object": %s}}
        """
                .formatted(eventId, apiVersion, type, dataObject);
    }

    static String paymentIntent(String id, String failureCode) {
        String error =
                failureCode == null
                        ? "null"
                        : "{\"type\": \"card_error\", \"code\": \"" + failureCode + "\"}";
        return """
        {"id": "%s", "object": "payment_intent", "amount": 930000, "currency": "vnd",
         "status": "%s", "last_payment_error": %s}
        """
                .formatted(
                        id, failureCode == null ? "succeeded" : "requires_payment_method", error);
    }

    static String sign(String payload) {
        return sign(payload, SECRET, Webhook.Util.getTimeNow());
    }

    static String sign(String payload, String secret, long timestamp) {
        try {
            return "t="
                    + timestamp
                    + ",v1="
                    + Webhook.Util.computeHmacSha256(secret, timestamp + "." + payload);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
