package com.strideshop.cart.infrastructure.restapi;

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
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.strideshop.cart.application.dto.AddCartItemCommand;
import com.strideshop.cart.application.dto.CartLineView;
import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.ChangeCartItemCommand;
import com.strideshop.cart.application.dto.RemoveCartItemCommand;
import com.strideshop.cart.application.port.driving.AddCartItemUseCase;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.cart.application.port.driving.ChangeCartItemUseCase;
import com.strideshop.cart.application.port.driving.MergeCartUseCase;
import com.strideshop.cart.application.port.driving.RemoveCartItemUseCase;
import com.strideshop.common.application.dto.MoneyView;

@WebMvcTest(CartController.class)
@Import(CartCookie.class)
class CartControllerTest {

    private static final UUID CART = UUID.randomUUID();
    private static final UUID SKU = UUID.randomUUID();

    @Autowired MockMvcTester mvc;
    @MockitoBean CartQueryUseCase cartQuery;
    @MockitoBean AddCartItemUseCase addItem;
    @MockitoBean ChangeCartItemUseCase changeItem;
    @MockitoBean RemoveCartItemUseCase removeItem;
    @MockitoBean MergeCartUseCase mergeCart;

    @Test
    void add_setsHttpOnlyCookieFor30Days_secureUnlessConfiguredOff() {
        when(addItem.execute(new AddCartItemCommand(CartOwner.guest(null), SKU, 1)))
                .thenReturn(cart(1));

        var result =
                mvc.post()
                        .uri("/api/v1/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skuId\":\"" + SKU + "\",\"quantity\":1}")
                        .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.data.totalQuantity").isEqualTo(1);
        assertThat(result).bodyJson().doesNotHavePath("$.data.id");
        assertThat(result).bodyJson().extractingPath("$.data.maxQuantityPerLine").isEqualTo(5);
        assertThat(result).bodyJson().extractingPath("$.data.lines[0].stock").isEqualTo("SHORT");
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie)
                .startsWith("cart_id=" + CART)
                // no profile here: the default must be Secure (review M4 R-2)
                .contains("Max-Age=2592000", "HttpOnly", "SameSite=Lax", "Path=/", "Secure");
        assertThat(result.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void add_withCookie_passesCartId() {
        when(addItem.execute(any())).thenReturn(cart(2));

        assertThat(
                        mvc.post()
                                .uri("/api/v1/cart/items")
                                .cookie(new Cookie("cart_id", CART.toString()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"skuId\":\"" + SKU + "\",\"quantity\":2}"))
                .hasStatusOk();
        verify(addItem).execute(new AddCartItemCommand(CartOwner.guest(CART), SKU, 2));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"skuId\":\"%s\",\"quantity\":0}",
                "{\"skuId\":\"%s\",\"quantity\":6}",
                "{\"skuId\":\"%s\"}",
                "{\"quantity\":1}"
            })
    void add_invalidBody_is400(String body) {
        assertThat(
                        mvc.post()
                                .uri("/api/v1/cart/items")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body.formatted(SKU)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.code")
                .isEqualTo("VALIDATION_FAILED");
        verifyNoInteractions(addItem);
    }

    @Test
    void get_badCookie_readsAsNoCart() {
        when(cartQuery.get(CartOwner.guest(null))).thenReturn(CartView.empty());

        assertThat(mvc.get().uri("/api/v1/cart").cookie(new Cookie("cart_id", "not-a-uuid")))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.lines")
                .asArray()
                .isEmpty();
    }

    @Test
    void count_returnsTotalQuantity() {
        when(cartQuery.count(CartOwner.guest(CART))).thenReturn(3);

        assertThat(
                        mvc.get()
                                .uri("/api/v1/cart/count")
                                .cookie(new Cookie("cart_id", CART.toString())))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data.count")
                .isEqualTo(3);
    }

    @Test
    void change_andRemove_useCookieAndPath() {
        when(changeItem.execute(any())).thenReturn(cart(4));
        when(removeItem.execute(any())).thenReturn(CartView.empty());
        Cookie cookie = new Cookie("cart_id", CART.toString());

        assertThat(
                        mvc.patch()
                                .uri("/api/v1/cart/items/" + SKU)
                                .cookie(cookie)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"quantity\":4}"))
                .hasStatusOk();
        assertThat(mvc.delete().uri("/api/v1/cart/items/" + SKU).cookie(cookie)).hasStatusOk();

        verify(changeItem).execute(new ChangeCartItemCommand(CartOwner.guest(CART), SKU, 4));
        verify(removeItem).execute(new RemoveCartItemCommand(CartOwner.guest(CART), SKU));
    }

    private static CartView cart(int quantity) {
        MoneyView price = new MoneyView(1_000_000, "VND");
        return new CartView(
                CART,
                List.of(
                        CartLineView.builder()
                                .skuId(SKU)
                                .quantity(quantity)
                                .available(true)
                                .unitPrice(price)
                                .listPrice(price)
                                .lineTotal(new MoneyView(1_000_000L * quantity, "VND"))
                                .stock("SHORT")
                                .build()),
                quantity,
                new MoneyView(1_000_000L * quantity, "VND"),
                null);
    }
}
