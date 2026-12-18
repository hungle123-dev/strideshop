package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.common.domain.model.Money;
import com.strideshop.inventory.domain.exception.StockShortageException;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.OrderDetailView;
import com.strideshop.ordering.application.dto.OrderViewer;
import com.strideshop.ordering.application.dto.PlaceOrderCommand;
import com.strideshop.ordering.application.dto.PlacedOrderView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.application.port.driving.CancelOrderUseCase;
import com.strideshop.ordering.application.port.driving.GetOrderUseCase;
import com.strideshop.ordering.application.port.driving.PlaceOrderUseCase;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.application.port.driving.StartCardPaymentUseCase;
import com.strideshop.ordering.domain.exception.CartEmptyException;
import com.strideshop.ordering.domain.exception.InvalidOrderTransitionException;
import com.strideshop.ordering.domain.exception.OrderNotFoundException;
import com.strideshop.ordering.domain.exception.OrderNotPayableException;
import com.strideshop.ordering.domain.exception.PriceChangedException;
import com.strideshop.ordering.domain.model.OrderStatus;
import com.strideshop.ordering.domain.model.PaymentMethod;
import com.strideshop.ordering.domain.model.ShippingAddress;
import com.strideshop.ordering.domain.model.ShippingMethod;
import com.strideshop.payment.application.dto.PaymentAttemptView;
import com.strideshop.payment.application.dto.RefundStatus;
import com.strideshop.payment.domain.exception.PaymentProviderUnavailableException;

@WebMvcTest(CheckoutController.class)
@Import(OrderAccessCookie.class)
class CheckoutControllerTest {

    private static final UUID CART = UUID.randomUUID();
    private static final UUID SKU = UUID.randomUUID();
    private static final String BODY = "{\"shippingMethod\":\"STANDARD\"}";

    @Autowired MockMvcTester mvc;
    @MockitoBean QuoteCheckoutUseCase quoteCheckout;
    @MockitoBean PlaceOrderUseCase placeOrder;
    @MockitoBean CartQueryUseCase cartQuery;
    @MockitoBean GetOrderUseCase getOrder;
    @MockitoBean StartCardPaymentUseCase startCardPayment;
    @MockitoBean CancelOrderUseCase cancelOrder;

    private static final String ORDER =
            """
            {"email": " Guest@Example.com ",
             "shippingAddress": {"fullName": "Nguyen Van A", "phone": "+84 900 000 000",
                                 "line1": "1 Duong ABC", "ward": "Phuong 1", "province": "Ha Noi"},
             "shippingMethod": "STANDARD", "paymentMethod": "%s",
             "expectedTotal": {"amount": 1830000, "currency": "VND"},
             "expectedCartVersion": 7}
            """;

    @BeforeEach
    void guestHasACart() {
        when(cartQuery.findId(CartOwner.guest(CART))).thenReturn(Optional.of(CART));
    }

    @Test
    void quote_readsCartCookie_andReturnsServerTotals() {
        when(quoteCheckout.quote(new QuoteCheckoutCommand(null, CART, ShippingMethod.STANDARD)))
                .thenReturn(quote());

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/quote")
                        .cookie(new Cookie("cart_id", CART.toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY)
                        .exchange();

        assertThat(result).hasStatusOk();
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.lines[0].skuId").isEqualTo(SKU.toString());
        json.extractingPath("$.data.lines[0].lineTotal.amount").isEqualTo(1_800_000);
        json.extractingPath("$.data.shippingMethod").isEqualTo("STANDARD");
        json.extractingPath("$.data.subtotal.amount").isEqualTo(1_800_000);
        json.extractingPath("$.data.discount.amount").isEqualTo(0);
        json.extractingPath("$.data.shippingFee.amount").isEqualTo(30_000);
        json.extractingPath("$.data.total.amount").isEqualTo(1_830_000);
        json.extractingPath("$.data.total.currency").isEqualTo("VND");
        // REV-07 U-1: the web sends it back when placing, so the order is the cart it showed
        json.extractingPath("$.data.cartVersion").isEqualTo(7);
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not-a-uuid"})
    void quote_missingOrBadCookie_meansNoCart(String cookie) {
        when(quoteCheckout.quote(any())).thenThrow(new CartEmptyException());

        var request =
                mvc.post()
                        .uri("/api/v1/checkout/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY);
        if (!cookie.isEmpty()) {
            request = request.cookie(new Cookie("cart_id", cookie));
        }
        var result = request.exchange();

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("CART_EMPTY");
        verify(quoteCheckout).quote(new QuoteCheckoutCommand(null, null, ShippingMethod.STANDARD));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"shippingMethod\":\"DRONE\"}"})
    void quote_missingOrUnknownShippingMethod_isBadRequest(String body) {
        var result =
                mvc.post()
                        .uri("/api/v1/checkout/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(quoteCheckout);
    }

    @Test
    void placeOrder_isCreatedWithLocation_andPassesNormalisedDetails() {
        when(placeOrder.place(any()))
                .thenReturn(
                        new PlacedOrderView(
                                "SS-2026-000123",
                                OrderStatus.PENDING_PAYMENT,
                                vnd(1_830_000),
                                Instant.parse("2026-12-11T10:15:00Z"),
                                "token-abc"));

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .cookie(new Cookie("cart_id", CART.toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER.formatted("CARD"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("/api/v1/checkout/orders/SS-2026-000123");
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .contains("order_access=token-abc")
                .contains("Path=/api/v1/checkout/orders")
                .contains("Max-Age=3600")
                .contains("HttpOnly")
                .contains("SameSite=Lax");
        var json = assertThat(result).bodyJson();
        json.doesNotHavePath("$.data.payment"); // asked for after commit, see startCardPayment
        json.doesNotHavePath("$.data.accessToken");
        json.extractingPath("$.data.orderNumber").isEqualTo("SS-2026-000123");
        json.extractingPath("$.data.status").isEqualTo("PENDING_PAYMENT");
        json.extractingPath("$.data.total.amount").isEqualTo(1_830_000);
        json.extractingPath("$.data.reservationExpiresAt").isEqualTo("2026-12-11T10:15:00Z");
        ArgumentCaptor<PlaceOrderCommand> sent = ArgumentCaptor.forClass(PlaceOrderCommand.class);
        verify(placeOrder).place(sent.capture());
        assertThat(sent.getValue().cartId()).isEqualTo(CART);
        assertThat(sent.getValue().email().value()).isEqualTo("guest@example.com");
        assertThat(sent.getValue().shippingAddress().phone()).isEqualTo("0900000000");
        assertThat(sent.getValue().paymentMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(sent.getValue().expectedTotal())
                .isEqualTo(Money.ofMinor(1_830_000, Currency.getInstance("VND")));
        assertThat(sent.getValue().expectedCartVersion()).isEqualTo(7);
    }

    @Test
    void placeOrder_cod_hasNoReservationDeadline() {
        when(placeOrder.place(any()))
                .thenReturn(
                        new PlacedOrderView(
                                "SS-2026-000124",
                                OrderStatus.CONFIRMED_COD,
                                vnd(1_830_000),
                                null,
                                "token-cod"));

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER.formatted("COD"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.CREATED);
        assertThat(result).bodyJson().extractingPath("$.data.reservationExpiresAt").isNull();
    }

    @Test
    void startCardPayment_readsTheAccessCookie_andReturnsTheClientSecretOnly() {
        when(startCardPayment.start("SS-2026-000123", new OrderViewer(null, "token-abc")))
                .thenReturn(new PaymentAttemptView("STRIPE", "pi_123", "pi_123_secret_abc"));

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders/SS-2026-000123/payment")
                        .cookie(new Cookie("order_access", "token-abc"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.provider").isEqualTo("STRIPE");
        json.extractingPath("$.data.clientSecret").isEqualTo("pi_123_secret_abc");
        json.doesNotHavePath("$.data.providerRef");
    }

    @Test
    void startCardPayment_gatewayDown_is503() {
        when(startCardPayment.start(any(), any()))
                .thenThrow(new PaymentProviderUnavailableException("SS-2026-000123", null));

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders/SS-2026-000123/payment")
                        .cookie(new Cookie("order_access", "token-abc"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(result)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("PAYMENT_PROVIDER_UNAVAILABLE");
    }

    @Test
    void startCardPayment_codOrder_is409() {
        when(startCardPayment.start(any(), any()))
                .thenThrow(new OrderNotPayableException("SS-2026-000123"));

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders/SS-2026-000123/payment")
                        .cookie(new Cookie("order_access", "token-abc"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("ORDER_NOT_PAYABLE");
    }

    @Test
    void guestOrder_readsTheAccessCookie_andShowsTheOrder() {
        when(getOrder.get("SS-2026-000123", new OrderViewer(null, "token-abc")))
                .thenReturn(detail());

        var result =
                mvc.get()
                        .uri("/api/v1/checkout/orders/SS-2026-000123")
                        .cookie(new Cookie("order_access", "token-abc"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.data.orderNumber").isEqualTo("SS-2026-000123");
        json.extractingPath("$.data.status").isEqualTo("PENDING_PAYMENT");
        json.extractingPath("$.data.paymentMethod").isEqualTo("CARD");
        json.extractingPath("$.data.placedAt").isEqualTo("2026-12-11T10:00:00Z");
        json.extractingPath("$.data.email").isEqualTo("guest@example.com");
        json.extractingPath("$.data.shippingAddress.fullName").isEqualTo("Nguyen Van A");
        json.extractingPath("$.data.shippingAddress.ward").isEqualTo("");
        json.extractingPath("$.data.lines[0].skuId").isEqualTo(SKU.toString());
        json.extractingPath("$.data.lines[0].productName").isEqualTo("Evo Runner");
        json.extractingPath("$.data.lines[0].colorName").isEqualTo("Midnight Black");
        json.extractingPath("$.data.lines[0].sizeLabel").isEqualTo("42");
        json.extractingPath("$.data.lines[0].imageUrl").isEqualTo("https://cdn.example/1.webp");
        json.extractingPath("$.data.lines[0].unitPrice.amount").isEqualTo(900_000);
        json.extractingPath("$.data.lines[0].quantity").isEqualTo(2);
        json.extractingPath("$.data.lines[0].lineTotal.amount").isEqualTo(1_800_000);
        json.extractingPath("$.data.subtotal.amount").isEqualTo(1_800_000);
        json.extractingPath("$.data.discount.amount").isEqualTo(0);
        json.extractingPath("$.data.shippingFee.amount").isEqualTo(30_000);
        json.extractingPath("$.data.total.amount").isEqualTo(1_830_000);
        json.extractingPath("$.data.statusHistory[0].status").isEqualTo("PENDING_PAYMENT");
        json.extractingPath("$.data.statusHistory[0].at").isEqualTo("2026-12-11T10:00:00Z");
        json.extractingPath("$.data.refundStatus").isEqualTo("NONE");
    }

    /** REV-07: "Đổi cách thanh toán" for a guest, with the access cookie like the payment page. */
    @Test
    void cancelUnpaid_readsTheAccessCookie_andShowsTheOrder() {
        OrderViewer guest = new OrderViewer(null, "secret-token");
        when(cancelOrder.cancelUnpaid("SS-2026-000123", guest)).thenReturn(detail());

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders/SS-2026-000123/cancel")
                        .cookie(new Cookie("order_access", "secret-token"))
                        .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result)
                .bodyJson()
                .extractingPath("$.data.orderNumber")
                .isEqualTo("SS-2026-000123");
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void cancelUnpaid_paidMeanwhile_is409() {
        when(cancelOrder.cancelUnpaid(any(), any()))
                .thenThrow(
                        new InvalidOrderTransitionException(
                                OrderStatus.PAID, OrderStatus.CANCELLED));

        var result = mvc.post().uri("/api/v1/checkout/orders/SS-2026-000123/cancel").exchange();

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void guestOrder_withoutCookie_isNotFound() {
        when(getOrder.get("SS-2026-000123", new OrderViewer(null, null)))
                .thenThrow(new OrderNotFoundException("SS-2026-000123"));

        var result = mvc.get().uri("/api/v1/checkout/orders/SS-2026-000123").exchange();

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("ORDER_NOT_FOUND");
    }

    private static OrderDetailView detail() {
        return new OrderDetailView(
                "SS-2026-000123",
                OrderStatus.PENDING_PAYMENT,
                PaymentMethod.CARD,
                Instant.parse("2026-12-11T10:00:00Z"),
                "guest@example.com",
                new ShippingAddress(
                        "Nguyen Van A", "0900000000", "1 Duong ABC", null, null, null, "Ha Noi"),
                List.of(
                        new OrderDetailView.Line(
                                SKU,
                                "Evo Runner",
                                "Midnight Black",
                                "42",
                                "https://cdn.example/1.webp",
                                vnd(900_000),
                                2,
                                vnd(1_800_000))),
                vnd(1_800_000),
                vnd(0),
                vnd(30_000),
                vnd(1_830_000),
                List.of(
                        new OrderDetailView.StatusStep(
                                OrderStatus.PENDING_PAYMENT,
                                Instant.parse("2026-12-11T10:00:00Z"))),
                RefundStatus.NONE);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "\"email\": \" Guest@Example.com \"|\"email\": \"not-an-email\"",
                "+84 900 000 000|12345",
                "\"line1\": \"1 Duong ABC\", |",
                "\"%s\"|\"PAYPAL\"",
                // BD-12: the total the customer saw must be there and be money
                "\"amount\": 1830000|\"amount\": -1",
                "\"amount\": 1830000, |",
                "\"currency\": \"VND\"|\"currency\": \"XYZ\"",
                "\"currency\": \"VND\"|\"currency\": \"VN\"",
                "{\"amount\": 1830000, \"currency\": \"VND\"}|null",
                // REV-07: the cart version the customer saw, likewise
                "\"expectedCartVersion\": 7|\"expectedCartVersion\": null",
                "\"expectedCartVersion\": 7|\"expectedCartVersion\": -1",
                // U-11: two-level addresses since 2025-07-01, the ward is required
                "\"ward\": \"Phuong 1\", |",
            })
    void placeOrder_invalidDetails_isBadRequest(String replacement) {
        String[] parts = replacement.split("\\|", -1);
        String body = ORDER.replace(parts[0], parts[1]).replace("%s", "COD");

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
        verifyNoInteractions(placeOrder);
    }

    @Test
    void placeOrder_priceChanged_isConflict_withBothTotals() {
        Currency vnd = Currency.getInstance("VND");
        when(placeOrder.place(any()))
                .thenThrow(
                        new PriceChangedException(
                                Money.ofMinor(1_830_000, vnd), Money.ofMinor(1_930_000, vnd)));

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .cookie(new Cookie("cart_id", CART.toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER.formatted("COD"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.code").isEqualTo("PRICE_CHANGED");
        json.extractingPath("$.expectedTotal.amount").isEqualTo(1_830_000);
        json.extractingPath("$.total.amount").isEqualTo(1_930_000);
        json.extractingPath("$.total.currency").isEqualTo("VND");
    }

    @Test
    void placeOrder_shortStock_listsEveryShortSku() {
        when(placeOrder.place(any()))
                .thenThrow(
                        new StockShortageException(
                                List.of(new StockShortageException.Shortage(SKU, 2, 1))));

        var result =
                mvc.post()
                        .uri("/api/v1/checkout/orders")
                        .cookie(new Cookie("cart_id", CART.toString()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER.formatted("COD"))
                        .exchange();

        assertThat(result).hasStatus(HttpStatus.CONFLICT);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$.code").isEqualTo("INSUFFICIENT_STOCK");
        json.extractingPath("$.shortages[0].skuId").isEqualTo(SKU.toString());
        json.extractingPath("$.shortages[0].requested").isEqualTo(2);
        json.extractingPath("$.shortages[0].available").isEqualTo(1);
    }

    private static CheckoutQuoteView quote() {
        CheckoutLineView line =
                CheckoutLineView.builder()
                        .skuId(SKU)
                        .productName("Evo Runner")
                        .colorName("Midnight Black")
                        .sizeLabel("42")
                        .imageUrl(null)
                        .unitPrice(vnd(900_000))
                        .quantity(2)
                        .lineTotal(vnd(1_800_000))
                        .build();
        return new CheckoutQuoteView(
                List.of(line),
                ShippingMethod.STANDARD,
                vnd(1_800_000),
                vnd(0),
                vnd(30_000),
                vnd(1_830_000),
                7L);
    }

    private static MoneyView vnd(long amount) {
        return new MoneyView(amount, "VND");
    }
}
