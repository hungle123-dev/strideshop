package com.strideshop.ordering.infrastructure.restapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.common.application.dto.MoneyView;
import com.strideshop.ordering.application.dto.CheckoutLineView;
import com.strideshop.ordering.application.dto.CheckoutQuoteView;
import com.strideshop.ordering.application.dto.QuoteCheckoutCommand;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.domain.exception.CartEmptyException;
import com.strideshop.ordering.domain.model.ShippingMethod;

@WebMvcTest(CheckoutController.class)
class CheckoutControllerTest {

    private static final UUID CART = UUID.randomUUID();
    private static final UUID SKU = UUID.randomUUID();
    private static final String BODY = "{\"shippingMethod\":\"STANDARD\"}";

    @Autowired MockMvcTester mvc;
    @MockitoBean QuoteCheckoutUseCase quoteCheckout;

    @Test
    void quote_readsCartCookie_andReturnsServerTotals() {
        when(quoteCheckout.quote(new QuoteCheckoutCommand(CART, ShippingMethod.STANDARD)))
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
        verify(quoteCheckout).quote(new QuoteCheckoutCommand(null, ShippingMethod.STANDARD));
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

    private static CheckoutQuoteView quote() {
        CheckoutLineView line =
                CheckoutLineView.builder()
                        .skuId(SKU)
                        .productName("Evo Runner")
                        .colorName("Core Black")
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
                vnd(1_830_000));
    }

    private static MoneyView vnd(long amount) {
        return new MoneyView(amount, "VND");
    }
}
