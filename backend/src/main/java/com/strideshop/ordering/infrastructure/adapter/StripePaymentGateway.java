package com.strideshop.ordering.infrastructure.adapter;

import java.util.Locale;
import java.util.UUID;

import com.strideshop.common.domain.model.Money;
import com.strideshop.ordering.application.dto.PaymentIntentView;
import com.strideshop.ordering.application.port.driven.PaymentGatewayPort;
import com.strideshop.ordering.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.ordering.domain.model.OrderNumber;
import com.strideshop.ordering.domain.model.PaymentProvider;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * PaymentIntent qua {@code stripe-java} (M3 plan D-4).
 *
 * <ul>
 *   <li>Số tiền gửi thẳng {@link Money#amountMinor()}: Stripe cũng tính theo đơn vị nhỏ nhất, và
 *       VND là tiền không có số lẻ ở cả hai phía (1 = 1 ₫).
 *   <li>Idempotency key của Stripe = id đơn: thư viện tự gửi lại khi lỗi mạng mà không sinh
 *       PaymentIntent thứ hai.
 *   <li>Hoàn tiền: không ghi số tiền nên Stripe hoàn toàn bộ (BD-16); idempotency key {@code
 *       refund-<id PaymentIntent>} nên webhook gửi lại không hoàn lần hai.
 *   <li>Metadata {@code orderId}, {@code orderNumber}: tra trên Stripe Dashboard và đối chiếu ở
 *       webhook (ORD-06).
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
public class StripePaymentGateway implements PaymentGatewayPort {

    private final StripeClient stripe;

    @Override
    public PaymentIntentView createPaymentIntent(
            UUID orderId, OrderNumber orderNumber, Money amount) {
        PaymentIntentCreateParams params =
                PaymentIntentCreateParams.builder()
                        .setAmount(amount.amountMinor())
                        .setCurrency(amount.currency().getCurrencyCode().toLowerCase(Locale.ROOT))
                        .addAllowedPaymentMethodType(
                                PaymentIntentCreateParams.AllowedPaymentMethodType.CARD)
                        .putMetadata("orderId", orderId.toString())
                        .putMetadata("orderNumber", orderNumber.value())
                        .build();
        RequestOptions options =
                RequestOptions.builder().setIdempotencyKey(orderId.toString()).build();
        try {
            PaymentIntent intent = stripe.v1().paymentIntents().create(params, options);
            log.info("payment.intent.created order={} ref={}", orderNumber, intent.getId());
            return toView(intent);
        } catch (StripeException e) {
            throw unavailable("create", orderNumber, e);
        }
    }

    @Override
    public PaymentIntentView retrievePaymentIntent(OrderNumber orderNumber, String providerRef) {
        try {
            return toView(stripe.v1().paymentIntents().retrieve(providerRef));
        } catch (StripeException e) {
            throw unavailable("retrieve", orderNumber, e);
        }
    }

    @Override
    public void refundPaymentIntent(OrderNumber orderNumber, String providerRef) {
        RefundCreateParams params =
                RefundCreateParams.builder()
                        .setPaymentIntent(providerRef)
                        .putMetadata("orderNumber", orderNumber.value())
                        .build();
        RequestOptions options =
                RequestOptions.builder().setIdempotencyKey("refund-" + providerRef).build();
        try {
            Refund refund = stripe.v1().refunds().create(params, options);
            log.info(
                    "payment.refund.created order={} ref={} refund={} status={}",
                    orderNumber,
                    providerRef,
                    refund.getId(),
                    refund.getStatus());
        } catch (StripeException e) {
            throw unavailable("refund", orderNumber, e);
        }
    }

    private static PaymentIntentView toView(PaymentIntent intent) {
        return new PaymentIntentView(
                PaymentProvider.STRIPE, intent.getId(), intent.getClientSecret());
    }

    private static PaymentProviderUnavailableException unavailable(
            String action, OrderNumber orderNumber, StripeException e) {
        log.warn(
                "payment.intent.{}.failed order={} status={} code={}",
                action,
                orderNumber,
                e.getStatusCode(),
                e.getCode());
        return new PaymentProviderUnavailableException(orderNumber.value(), e);
    }
}
