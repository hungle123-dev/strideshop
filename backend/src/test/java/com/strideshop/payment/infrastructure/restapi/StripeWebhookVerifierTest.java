package com.strideshop.payment.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.strideshop.payment.application.dto.ProviderEventCommand;
import com.strideshop.payment.domain.exception.InvalidWebhookSignatureException;
import com.strideshop.payment.infrastructure.config.PaymentProperties;
import com.stripe.net.Webhook;

/** ORD-06: only Stripe can make a webhook we act on (FR-CHK-07). */
class StripeWebhookVerifierTest {

    private final StripeWebhookVerifier verifier = verifier(StripeTestEvents.SECRET);

    @Test
    void succeeded_signedWithOurSecret_becomesACommand() {
        String body = StripeTestEvents.succeeded("evt_1", "pi_1");

        assertThat(verifier.verify(body, StripeTestEvents.sign(body)))
                .contains(
                        new ProviderEventCommand(
                                "evt_1",
                                "payment_intent.succeeded",
                                ProviderEventCommand.Kind.SUCCEEDED,
                                "pi_1",
                                null));
    }

    @Test
    void failed_carriesTheDeclineCode() {
        String body = StripeTestEvents.failed("evt_2", "pi_1", "card_declined");

        assertThat(verifier.verify(body, StripeTestEvents.sign(body)))
                .hasValueSatisfying(
                        command -> {
                            assertThat(command.kind()).isEqualTo(ProviderEventCommand.Kind.FAILED);
                            assertThat(command.failureCode()).isEqualTo("card_declined");
                        });
    }

    @Test
    void otherEventTypes_areIgnored() {
        String body =
                StripeTestEvents.event(
                        "evt_3",
                        "payment_intent.created",
                        StripeTestEvents.paymentIntent("pi_1", null));

        assertThat(verifier.verify(body, StripeTestEvents.sign(body))).isEmpty();
    }

    @Test
    void eventFromAnotherApiVersion_isStillRead() {
        String body =
                StripeTestEvents.event(
                        "evt_4",
                        "payment_intent.succeeded",
                        StripeTestEvents.paymentIntent("pi_9", null),
                        "2020-08-27");

        assertThat(verifier.verify(body, StripeTestEvents.sign(body)))
                .hasValueSatisfying(command -> assertThat(command.providerRef()).isEqualTo("pi_9"));
    }

    @Test
    void eventWithoutApiVersion_isStillRead_notA500() {
        String body =
                "{\"id\": \"evt_6\", \"object\": \"event\", \"type\": \"payment_intent.succeeded\","
                        + " \"data\": {\"object\": "
                        + StripeTestEvents.paymentIntent("pi_7", null)
                        + "}}";

        assertThat(verifier.verify(body, StripeTestEvents.sign(body)))
                .hasValueSatisfying(command -> assertThat(command.providerRef()).isEqualTo("pi_7"));
    }

    @Test
    void wrongSecret_isRejected() {
        String body = StripeTestEvents.succeeded("evt_1", "pi_1");
        String forged = StripeTestEvents.sign(body, "whsec_attacker", Webhook.Util.getTimeNow());

        assertThatThrownBy(() -> verifier.verify(body, forged))
                .isInstanceOf(InvalidWebhookSignatureException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_WEBHOOK_SIGNATURE");
    }

    @Test
    void bodyChangedAfterSigning_isRejected() {
        String body = StripeTestEvents.succeeded("evt_1", "pi_1");
        String signature = StripeTestEvents.sign(body);

        assertThatThrownBy(() -> verifier.verify(body.replace("pi_1", "pi_2"), signature))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void oldSignature_isRejected_soAnOldDeliveryCannotBeReplayed() {
        String body = StripeTestEvents.succeeded("evt_1", "pi_1");
        long tenMinutesAgo = Webhook.Util.getTimeNow() - 600;

        assertThatThrownBy(
                        () ->
                                verifier.verify(
                                        body,
                                        StripeTestEvents.sign(
                                                body, StripeTestEvents.SECRET, tenMinutesAgo)))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void missingHeader_isRejected() {
        String body = StripeTestEvents.succeeded("evt_1", "pi_1");

        assertThatThrownBy(() -> verifier.verify(body, null))
                .isInstanceOf(InvalidWebhookSignatureException.class)
                .hasMessageContaining("missing");
        assertThatThrownBy(() -> verifier.verify(body, " "))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void noSecretConfigured_rejectsEverything() {
        String body = StripeTestEvents.succeeded("evt_1", "pi_1");

        assertThatThrownBy(() -> verifier("").verify(body, StripeTestEvents.sign(body)))
                .isInstanceOf(InvalidWebhookSignatureException.class)
                .hasMessageContaining("not configured");
    }

    @Test
    void signedButNotAnEvent_isRejected() {
        String body = "not json";

        assertThatThrownBy(() -> verifier.verify(body, StripeTestEvents.sign(body)))
                .isInstanceOf(InvalidWebhookSignatureException.class)
                .hasMessageContaining("not a Stripe event");
    }

    @Test
    void succeededAboutSomethingElseThanAPaymentIntent_isRejected() {
        String body =
                StripeTestEvents.event(
                        "evt_5",
                        "payment_intent.succeeded",
                        "{\"id\": \"ch_1\", \"object\": \"charge\"}");

        assertThatThrownBy(() -> verifier.verify(body, StripeTestEvents.sign(body)))
                .isInstanceOf(InvalidWebhookSignatureException.class)
                .hasMessageContaining("PaymentIntent");
    }

    private static StripeWebhookVerifier verifier(String secret) {
        PaymentProperties properties = new PaymentProperties();
        properties.getStripe().setWebhookSecret(secret);
        properties.getStripe().setWebhookTolerance(Duration.ofMinutes(5));
        return new StripeWebhookVerifier(properties);
    }
}
