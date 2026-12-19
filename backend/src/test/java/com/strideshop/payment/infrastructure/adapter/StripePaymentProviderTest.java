package com.strideshop.payment.infrastructure.adapter;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.notContaining;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Arrays;
import java.util.Currency;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.strideshop.common.domain.model.Money;
import com.strideshop.payment.application.dto.ProviderAttemptRequest;
import com.strideshop.payment.application.dto.ProviderAttemptView;
import com.strideshop.payment.application.dto.ProviderPaymentStatus;
import com.strideshop.payment.application.dto.RefundOutcome;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.payment.domain.model.PaymentProvider;
import com.strideshop.payment.infrastructure.config.PaymentConfiguration;
import com.strideshop.payment.infrastructure.config.PaymentProperties;
import com.stripe.exception.StripeException;

/**
 * ORD-05 acceptance: the Stripe adapter against a fake Stripe HTTP API (WireMock), so CI never
 * calls the network. Checks what goes over the wire, not Stripe itself; and that Stripe's words
 * stop here (ADR-0012).
 */
class StripePaymentProviderTest {

    private static final UUID ORDER = UUID.fromString("0b9c6f5e-1111-4222-8333-944455556666");
    private static final String NUMBER = "SS-2026-000123";
    private static final String KEY = "7d1e2c3b-0000-4000-8000-000000000001-1";
    private static final Money AMOUNT = Money.ofMinor(1_830_000, Currency.getInstance("VND"));
    private static final ProviderAttemptRequest REQUEST =
            new ProviderAttemptRequest(KEY, ORDER, NUMBER, AMOUNT);

    private WireMockServer stripe;
    private StripePaymentProvider gateway;

    @BeforeEach
    void start() {
        stripe = new WireMockServer(wireMockConfig().dynamicPort());
        stripe.start();
        PaymentProperties.Stripe config = new PaymentProperties.Stripe();
        config.setSecretKey("sk_test_123");
        config.setApiBase(stripe.baseUrl());
        config.setReadTimeout(Duration.ofSeconds(2));
        config.setMaxNetworkRetries(0);
        gateway = new StripePaymentProvider(PaymentConfiguration.stripeClient(config));
    }

    @AfterEach
    void stop() {
        stripe.stop();
    }

    @Test
    void isTheStripeProvider() {
        assertThat(gateway.provider()).isEqualTo(PaymentProvider.STRIPE);
    }

    @Test
    void createsAnIntentForTheAttempt_andReturnsItsClientSecret() {
        stripe.stubFor(
                post(urlEqualTo("/v1/payment_intents"))
                        .willReturn(
                                aResponse()
                                        .withStatus(200)
                                        .withHeader("Content-Type", "application/json")
                                        .withBody(
                                                """
                                                {"id": "pi_3Abc", "object": "payment_intent",
                                                 "amount": 1830000, "currency": "vnd",
                                                 "client_secret": "pi_3Abc_secret_xyz",
                                                 "status": "requires_payment_method"}
                                                """)));

        ProviderAttemptView intent = gateway.createAttempt(REQUEST);

        assertThat(intent)
                .isEqualTo(
                        new ProviderAttemptView(
                                PaymentProvider.STRIPE, "pi_3Abc", "pi_3Abc_secret_xyz"));
        stripe.verify(
                postRequestedFor(urlEqualTo("/v1/payment_intents"))
                        .withHeader("Authorization", equalTo("Bearer sk_test_123"))
                        // Retries after a network error reuse the key: never a second intent.
                        .withHeader("Idempotency-Key", equalTo(KEY))
                        // VND has no minor unit, here or at Stripe: 1 830 000 ₫ is 1830000.
                        .withRequestBody(containing("amount=1830000"))
                        .withRequestBody(containing("currency=vnd"))
                        .withRequestBody(containing("=card"))
                        .withRequestBody(containing("metadata[orderNumber]=SS-2026-000123"))
                        .withRequestBody(containing("metadata[orderId]=" + ORDER)));
    }

    @Test
    void stripeError_isProviderUnavailable_503_withTheStripeCause() {
        stripe.stubFor(
                post(urlEqualTo("/v1/payment_intents"))
                        .willReturn(
                                aResponse()
                                        .withStatus(400)
                                        .withHeader("Content-Type", "application/json")
                                        .withBody(
                                                """
                                                {"error": {"type": "invalid_request_error",
                                                 "code": "amount_too_small",
                                                 "message": "Amount must be at least ..."}}
                                                """)));

        assertThatThrownBy(() -> gateway.createAttempt(REQUEST))
                .isInstanceOf(PaymentProviderUnavailableException.class)
                .hasFieldOrPropertyWithValue("code", "PAYMENT_PROVIDER_UNAVAILABLE")
                .hasCauseInstanceOf(StripeException.class);
    }

    @Test
    void stripeTooSlow_isProviderUnavailable() {
        stripe.stubFor(
                post(urlEqualTo("/v1/payment_intents"))
                        .willReturn(aResponse().withStatus(200).withFixedDelay(3_000)));

        assertThatThrownBy(() -> gateway.createAttempt(REQUEST))
                .isInstanceOf(PaymentProviderUnavailableException.class);
    }

    @Test
    void stripeHanging_givesUpWithinTheWorstCallTime_afterOneRetry() {
        // PAY-01 (TD-15): khách ở bước thanh toán và job đều biết chờ tối đa bao lâu
        PaymentProperties.Stripe config = new PaymentProperties.Stripe();
        config.setSecretKey("sk_test_123");
        config.setApiBase(stripe.baseUrl());
        config.setReadTimeout(Duration.ofMillis(500));
        config.setMaxNetworkRetries(1);
        StripePaymentProvider retrying =
                new StripePaymentProvider(PaymentConfiguration.stripeClient(config));
        stripe.stubFor(
                post(urlEqualTo("/v1/payment_intents"))
                        .willReturn(aResponse().withStatus(200).withFixedDelay(5_000)));

        long start = System.nanoTime();
        assertThatThrownBy(() -> retrying.createAttempt(REQUEST))
                .isInstanceOf(PaymentProviderUnavailableException.class);
        Duration took = Duration.ofNanos(System.nanoTime() - start);

        assertThat(took).isLessThan(config.worstCallTime());
        stripe.verify(2, postRequestedFor(urlEqualTo("/v1/payment_intents")));
    }

    @Test
    void retrievesAnExistingIntent_forItsClientSecret() {
        stripe.stubFor(
                get(urlEqualTo("/v1/payment_intents/pi_3Abc"))
                        .willReturn(
                                aResponse()
                                        .withStatus(200)
                                        .withHeader("Content-Type", "application/json")
                                        .withBody(
                                                """
                                                {"id": "pi_3Abc", "object": "payment_intent",
                                                 "client_secret": "pi_3Abc_secret_xyz",
                                                 "status": "requires_payment_method"}
                                                """)));

        assertThat(gateway.resumeAttempt(NUMBER, "pi_3Abc"))
                .isEqualTo(
                        new ProviderAttemptView(
                                PaymentProvider.STRIPE, "pi_3Abc", "pi_3Abc_secret_xyz"));
        stripe.verify(
                getRequestedFor(urlEqualTo("/v1/payment_intents/pi_3Abc"))
                        .withHeader("Authorization", equalTo("Bearer sk_test_123")));
    }

    @Test
    void retrieveError_isProviderUnavailable() {
        stripe.stubFor(
                get(urlEqualTo("/v1/payment_intents/pi_gone"))
                        .willReturn(
                                aResponse()
                                        .withStatus(404)
                                        .withHeader("Content-Type", "application/json")
                                        .withBody(
                                                """
                                                {"error": {"type": "invalid_request_error",
                                                 "code": "resource_missing"}}
                                                """)));

        assertThatThrownBy(() -> gateway.resumeAttempt(NUMBER, "pi_gone"))
                .isInstanceOf(PaymentProviderUnavailableException.class)
                .hasCauseInstanceOf(StripeException.class);
    }

    // ORD-07, BD-10: what the expiry job needs to know about an intent

    @ParameterizedTest
    @CsvSource({
        "requires_payment_method, OPEN",
        "requires_confirmation, OPEN",
        "requires_action, OPEN",
        "processing, PROCESSING",
        "requires_capture, PROCESSING",
        "succeeded, SUCCEEDED",
        "canceled, CANCELED"
    })
    void status_mapsStripeStatusToWhatPaymentMustDo(
            String stripeStatus, ProviderPaymentStatus expected) {
        givenIntent(200, "pi_3Abc", stripeStatus);

        assertThat(gateway.status(NUMBER, "pi_3Abc")).isEqualTo(expected);
    }

    @Test
    void statusError_isProviderUnavailable() {
        stripe.stubFor(get(urlEqualTo("/v1/payment_intents/pi_3Abc")).willReturn(stripeError(500)));

        assertThatThrownBy(() -> gateway.status(NUMBER, "pi_3Abc"))
                .isInstanceOf(PaymentProviderUnavailableException.class);
    }

    @Test
    void cancel_postsToStripe_andReturnsCanceled() {
        stripe.stubFor(
                post(urlEqualTo("/v1/payment_intents/pi_3Abc/cancel"))
                        .willReturn(intentBody(200, "pi_3Abc", "canceled")));

        assertThat(gateway.cancel(NUMBER, "pi_3Abc")).isEqualTo(ProviderPaymentStatus.CANCELED);
        stripe.verify(postRequestedFor(urlEqualTo("/v1/payment_intents/pi_3Abc/cancel")));
    }

    @Test
    void cancelRefused_becauseItWasPaid_returnsSucceeded() {
        // Stripe answers 400 when the intent is no longer cancelable; ask what it is instead
        stripe.stubFor(
                post(urlEqualTo("/v1/payment_intents/pi_3Abc/cancel"))
                        .willReturn(stripeError(400)));
        givenIntent(200, "pi_3Abc", "succeeded");

        assertThat(gateway.cancel(NUMBER, "pi_3Abc")).isEqualTo(ProviderPaymentStatus.SUCCEEDED);
    }

    @Test
    void cancelRefused_butStillAwaitingPayment_isProviderUnavailable() {
        stripe.stubFor(
                post(urlEqualTo("/v1/payment_intents/pi_3Abc/cancel"))
                        .willReturn(stripeError(400)));
        givenIntent(200, "pi_3Abc", "requires_payment_method");

        assertThatThrownBy(() -> gateway.cancel(NUMBER, "pi_3Abc"))
                .isInstanceOf(PaymentProviderUnavailableException.class)
                .hasCauseInstanceOf(StripeException.class);
    }

    @Test
    void cancelError_isProviderUnavailable() {
        stripe.stubFor(
                post(urlEqualTo("/v1/payment_intents/pi_3Abc/cancel"))
                        .willReturn(stripeError(500)));

        assertThatThrownBy(() -> gateway.cancel(NUMBER, "pi_3Abc"))
                .isInstanceOf(PaymentProviderUnavailableException.class);
    }

    private void givenIntent(int httpStatus, String id, String status) {
        stripe.stubFor(
                get(urlEqualTo("/v1/payment_intents/" + id))
                        .willReturn(intentBody(httpStatus, id, status)));
    }

    private static ResponseDefinitionBuilder intentBody(int httpStatus, String id, String status) {
        return aResponse()
                .withStatus(httpStatus)
                .withHeader("Content-Type", "application/json")
                .withBody(
                        """
                        {"id": "%s", "object": "payment_intent", "status": "%s"}
                        """
                                .formatted(id, status));
    }

    private static ResponseDefinitionBuilder stripeError(int httpStatus) {
        String type = httpStatus == 400 ? "invalid_request_error" : "api_error";
        return aResponse()
                .withStatus(httpStatus)
                .withHeader("Content-Type", "application/json")
                .withBody(
                        """
                        {"error": {"type": "%s", "code": "payment_intent_unexpected_state"}}
                        """
                                .formatted(type));
    }

    @Test
    void refund_noRefundYet_createsOneForTheWholeIntent_withTheFirstKey() {
        givenRefunds();
        stripe.stubFor(post(urlEqualTo("/v1/refunds")).willReturn(json(refund("succeeded"))));

        assertThat(gateway.refund(NUMBER, "pi_3Abc")).isEqualTo(RefundOutcome.DONE);

        stripe.verify(
                postRequestedFor(urlEqualTo("/v1/refunds"))
                        .withHeader("Idempotency-Key", equalTo("refund-pi_3Abc"))
                        .withRequestBody(containing("payment_intent=pi_3Abc"))
                        .withRequestBody(containing("metadata[orderNumber]=SS-2026-000123"))
                        // BD-16: no amount → Stripe refunds everything
                        .withRequestBody(notContaining("amount")));
    }

    @Test
    void refund_createdButPending_isNotDone() {
        // REV-08: Stripe accepts the refund but holds it while the balance is too low
        givenRefunds();
        stripe.stubFor(post(urlEqualTo("/v1/refunds")).willReturn(json(refund("pending"))));

        assertThat(gateway.refund(NUMBER, "pi_3Abc")).isEqualTo(RefundOutcome.PENDING);
    }

    @Test
    void refund_alreadyPending_onlyReportsIt_withoutASecondRefund() {
        givenRefunds("pending");

        assertThat(gateway.refund(NUMBER, "pi_3Abc")).isEqualTo(RefundOutcome.PENDING);
        stripe.verify(0, postRequestedFor(urlEqualTo("/v1/refunds")));
    }

    @Test
    void refund_alreadySucceeded_isDone_evenAfterAnEarlierFailure() {
        givenRefunds("failed", "succeeded");

        assertThat(gateway.refund(NUMBER, "pi_3Abc")).isEqualTo(RefundOutcome.DONE);
        stripe.verify(0, postRequestedFor(urlEqualTo("/v1/refunds")));
    }

    @Test
    void refund_earlierOneFailed_triesAgainWithANewKey() {
        givenRefunds("failed");
        stripe.stubFor(post(urlEqualTo("/v1/refunds")).willReturn(json(refund("succeeded"))));

        assertThat(gateway.refund(NUMBER, "pi_3Abc")).isEqualTo(RefundOutcome.DONE);
        stripe.verify(
                postRequestedFor(urlEqualTo("/v1/refunds"))
                        .withHeader("Idempotency-Key", equalTo("refund-pi_3Abc-1")));
    }

    @Test
    void refund_failedTooOften_givesUp_forReconciliation() {
        givenRefunds("failed", "canceled", "failed");

        assertThat(gateway.refund(NUMBER, "pi_3Abc")).isEqualTo(RefundOutcome.FAILED);
        stripe.verify(0, postRequestedFor(urlEqualTo("/v1/refunds")));
    }

    @Test
    void refundError_isProviderUnavailable_soItIsRetried() {
        stripe.stubFor(
                get(urlPathEqualTo("/v1/refunds"))
                        .willReturn(
                                aResponse()
                                        .withStatus(500)
                                        .withHeader("Content-Type", "application/json")
                                        .withBody("{\"error\": {\"type\": \"api_error\"}}")));

        assertThatThrownBy(() -> gateway.refund(NUMBER, "pi_3Abc"))
                .isInstanceOf(PaymentProviderUnavailableException.class);
    }

    private void givenRefunds(String... statuses) {
        String data =
                Arrays.stream(statuses)
                        .map(StripePaymentProviderTest::refund)
                        .collect(Collectors.joining(","));
        stripe.stubFor(
                get(urlPathEqualTo("/v1/refunds"))
                        .withQueryParam("payment_intent", equalTo("pi_3Abc"))
                        .willReturn(
                                json(
                                        """
                                        {"object": "list", "url": "/v1/refunds",
                                         "has_more": false, "data": [%s]}
                                        """
                                                .formatted(data))));
    }

    private static String refund(String status) {
        return """
        {"id": "re_%s", "object": "refund", "amount": 1830000, "currency": "vnd",
         "payment_intent": "pi_3Abc", "status": "%s"}
        """
                .formatted(status, status);
    }

    private static ResponseDefinitionBuilder json(String body) {
        return aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(body);
    }
}
