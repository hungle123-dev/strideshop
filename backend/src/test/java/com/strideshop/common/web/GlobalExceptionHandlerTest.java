package com.strideshop.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.cart.domain.exception.CartItemNotFoundException;
import com.strideshop.cart.domain.exception.CartLineLimitExceededException;
import com.strideshop.cart.domain.exception.SkuOutOfStockException;
import com.strideshop.catalog.domain.exception.DuplicateColorwayException;
import com.strideshop.catalog.domain.exception.DuplicateSizeException;
import com.strideshop.catalog.domain.exception.InvalidPriceException;
import com.strideshop.catalog.domain.exception.InvalidProductException;
import com.strideshop.catalog.domain.exception.ProductNotPublishableException;
import com.strideshop.common.domain.error.DomainException;
import com.strideshop.common.web.idempotency.IdempotencyKeyRequiredException;
import com.strideshop.common.web.idempotency.IdempotencyKeyReusedException;
import com.strideshop.common.web.idempotency.RequestInProgressException;
import com.strideshop.identity.domain.exception.AccessForbiddenException;
import com.strideshop.identity.domain.exception.InvalidCredentialsException;
import com.strideshop.identity.domain.exception.LoginRequiredException;
import com.strideshop.identity.domain.exception.OriginNotAllowedException;
import com.strideshop.identity.domain.exception.RefreshRacedException;
import com.strideshop.identity.domain.exception.SessionEndedException;
import com.strideshop.inventory.domain.exception.ReservationNotActiveException;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.inventory.domain.exception.StockShortageException.Shortage;
import com.strideshop.inventory.domain.model.ReservationStatus;
import com.strideshop.ordering.domain.exception.CheckoutInProgressException;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.exception.OrderNotPayableException;
import com.strideshop.ordering.domain.exception.OrderTotalMismatchException;
import com.strideshop.ordering.domain.exception.PreviousOrderPaymentPendingException;
import com.strideshop.ordering.domain.exception.ReturnWindowExpiredException;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.payment.domain.exception.PaymentClosedException;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;
import com.strideshop.pricing.domain.exception.PromoCodeExhaustedException;
import com.strideshop.pricing.domain.exception.PromoCodeExpiredException;
import com.strideshop.pricing.domain.exception.PromoCodeInvalidException;

/**
 * CAT-08: every error leaves as {@code application/problem+json} with the fields of docs/06 §3, and
 * {@code X-Request-Id} is echoed or generated (NFR-OBS-01). A test-only controller throws the
 * errors.
 */
@WebMvcTest(GlobalExceptionHandlerTest.ErrorController.class)
@Import(GlobalExceptionHandlerTest.ErrorController.class)
class GlobalExceptionHandlerTest {

    @Autowired MockMvcTester mvc;

    @RestController
    static class ErrorController {

        static DomainException next;

        @GetMapping("/test/domain")
        void domain() {
            throw next;
        }

        @GetMapping("/test/stale")
        void stale() {
            throw new ObjectOptimisticLockingFailureException("CartJpaEntity", UUID.randomUUID());
        }

        @GetMapping("/test/boom")
        void boom() {
            throw new IllegalStateException("secret internal detail");
        }

        @PostMapping("/test/body")
        void body(@Valid @RequestBody Body body) {}

        @GetMapping("/test/param")
        void param(@RequestParam @Max(96) int size) {}

        record Body(@NotBlank String name, @Positive int quantity) {}
    }

    static Stream<Arguments> domainErrors() {
        UUID id = UUID.randomUUID();
        return Stream.of(
                Arguments.of(new InvalidProductException("bad"), HttpStatus.BAD_REQUEST),
                Arguments.of(new InvalidPriceException("bad"), HttpStatus.BAD_REQUEST),
                Arguments.of(new CartLineLimitExceededException(10, 11), HttpStatus.CONFLICT),
                Arguments.of(new OrderTotalMismatchException("bad"), HttpStatus.BAD_REQUEST),
                Arguments.of(new PromoCodeInvalidException("bad"), HttpStatus.BAD_REQUEST),
                Arguments.of(new PromoCodeExpiredException("bad"), HttpStatus.BAD_REQUEST),
                Arguments.of(new CartItemNotFoundException(id), HttpStatus.NOT_FOUND),
                Arguments.of(
                        new DuplicateColorwayException("mesa", "TC75806"), HttpStatus.CONFLICT),
                Arguments.of(new DuplicateSizeException("TC75806", "42"), HttpStatus.CONFLICT),
                Arguments.of(new ProductNotPublishableException("mesa"), HttpStatus.CONFLICT),
                Arguments.of(
                        new StockShortageException(List.of(new Shortage(id, 2, 1))),
                        HttpStatus.CONFLICT),
                Arguments.of(
                        new ReservationNotActiveException(id, ReservationStatus.COMMITTED),
                        HttpStatus.CONFLICT),
                Arguments.of(
                        new InvalidOrderTransitionException(
                                OrderStatus.DELIVERED, OrderStatus.PAID),
                        HttpStatus.CONFLICT),
                Arguments.of(
                        new ReturnWindowExpiredException(Duration.ofDays(30)), HttpStatus.CONFLICT),
                Arguments.of(new PromoCodeExhaustedException("bad"), HttpStatus.CONFLICT),
                Arguments.of(new IdempotencyKeyRequiredException(), HttpStatus.BAD_REQUEST),
                Arguments.of(new RequestInProgressException(), HttpStatus.CONFLICT),
                Arguments.of(new IdempotencyKeyReusedException(), HttpStatus.UNPROCESSABLE_CONTENT),
                Arguments.of(new SkuOutOfStockException(id), HttpStatus.CONFLICT),
                Arguments.of(new OrderNotPayableException("SS-2026-000001"), HttpStatus.CONFLICT),
                Arguments.of(
                        new PaymentProviderUnavailableException("SS-2026-000001", null),
                        HttpStatus.SERVICE_UNAVAILABLE),
                Arguments.of(new PaymentClosedException("SS-2026-000001"), HttpStatus.CONFLICT),
                Arguments.of(new CheckoutInProgressException(id), HttpStatus.CONFLICT),
                Arguments.of(new InvalidCredentialsException(), HttpStatus.UNAUTHORIZED),
                Arguments.of(new SessionEndedException(), HttpStatus.UNAUTHORIZED),
                Arguments.of(new LoginRequiredException(), HttpStatus.UNAUTHORIZED),
                Arguments.of(new AccessForbiddenException(), HttpStatus.FORBIDDEN),
                Arguments.of(new OriginNotAllowedException(), HttpStatus.FORBIDDEN),
                Arguments.of(new RefreshRacedException(), HttpStatus.CONFLICT),
                Arguments.of(
                        new PreviousOrderPaymentPendingException("SS-2026-000001"),
                        HttpStatus.SERVICE_UNAVAILABLE));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("domainErrors")
    void domainError_becomesProblemWithItsCode(DomainException error, HttpStatus status) {
        ErrorController.next = error;

        MvcTestResult result = mvc.get().uri("/test/domain").exchange();

        assertThat(result).hasStatus(status).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        String type =
                GlobalExceptionHandler.TYPE_PREFIX
                        + error.getCode().toLowerCase().replace('_', '-');
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo(error.getCode());
        assertThat(result).bodyJson().extractingPath("$.type").isEqualTo(type);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(status.value());
        assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo(error.getMessage());
        assertThat(result).bodyJson().extractingPath("$.instance").isEqualTo("/test/domain");
        assertThat(result)
                .bodyJson()
                .extractingPath("$.title")
                .isEqualTo(GlobalExceptionHandler.titleOf(error.getCode()));
    }

    @Test
    void optimisticLockFailure_isConflict_withoutLeakingEntity() throws Exception {
        MvcTestResult result = mvc.get().uri("/test/stale").exchange();

        assertThat(result)
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CONCURRENT_MODIFICATION");
        assertThat(result)
                .bodyJson()
                .extractingPath("$.type")
                .isEqualTo(GlobalExceptionHandler.TYPE_PREFIX + "concurrent-modification");
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("CartJpaEntity");
    }

    @Test
    void invalidBody_listsEveryBadField() {
        assertThat(
                        mvc.post()
                                .uri("/test/body")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\" \",\"quantity\":0}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.code")
                                    .isEqualTo("VALIDATION_FAILED");
                            assertThat(json)
                                    .extractingPath("$.errors[*].field")
                                    .asArray()
                                    .containsExactlyInAnyOrder("name", "quantity");
                        });
    }

    @Test
    void malformedJson_isValidationFailed() {
        assertThat(
                        mvc.post()
                                .uri("/test/body")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{not json"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void paramOutOfRange_namesTheParam() {
        assertThat(mvc.get().uri("/test/param?size=500"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .satisfies(
                        json -> {
                            assertThat(json)
                                    .extractingPath("$.code")
                                    .isEqualTo("VALIDATION_FAILED");
                            assertThat(json).extractingPath("$.errors[0].field").isEqualTo("size");
                        });
    }

    @Test
    void paramOfWrongType_isValidationFailed() {
        assertThat(mvc.get().uri("/test/param?size=abc"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void missingParam_isValidationFailed() {
        assertThat(mvc.get().uri("/test/param"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("VALIDATION_FAILED");
    }

    @Test
    void unknownRoute_isNotFound() {
        assertThat(mvc.get().uri("/test/nothing-here"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("NOT_FOUND");
    }

    @Test
    void wrongMethod_isMethodNotAllowed() {
        assertThat(mvc.delete().uri("/test/domain"))
                .hasStatus(HttpStatus.METHOD_NOT_ALLOWED)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void unsupportedMediaType_isRejected() {
        assertThat(mvc.post().uri("/test/body").contentType(MediaType.TEXT_PLAIN).content("x"))
                .hasStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void unexpectedError_is500_withoutLeakingDetails() throws Exception {
        MvcTestResult result = mvc.get().uri("/test/boom").exchange();

        assertThat(result)
                .hasStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("INTERNAL_ERROR");
        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("secret internal detail")
                .doesNotContain("IllegalStateException");
    }

    @Test
    void requestId_isEchoedInHeaderAndBody() {
        ErrorController.next = new InvalidProductException("bad");

        MvcTestResult result =
                mvc.get().uri("/test/domain").header(RequestIdFilter.HEADER, "abc-123").exchange();

        assertThat(result).hasHeader(RequestIdFilter.HEADER, "abc-123");
        assertThat(result).bodyJson().extractingPath("$.requestId").isEqualTo("abc-123");
    }

    @Test
    void requestId_isGenerated_whenMissingOrUnsafe() {
        for (String sent : List.of("", "has space", "x".repeat(65), "line\nbreak")) {
            MvcTestResult result =
                    sent.isEmpty()
                            ? mvc.get().uri("/test/param?size=1").exchange()
                            : mvc.get()
                                    .uri("/test/param?size=1")
                                    .header(RequestIdFilter.HEADER, sent)
                                    .exchange();

            assertThat(result).hasStatusOk();
            assertThat(result.getResponse().getHeader(RequestIdFilter.HEADER))
                    .isNotEqualTo(sent)
                    .matches("[0-9a-f-]{36}");
        }
    }

    @Test
    void titleOf_turnsCodeIntoSentence() {
        assertThat(GlobalExceptionHandler.titleOf("INSUFFICIENT_STOCK"))
                .isEqualTo("Insufficient stock");
    }
}
