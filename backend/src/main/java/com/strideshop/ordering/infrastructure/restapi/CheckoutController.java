package com.strideshop.ordering.infrastructure.restapi;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.ordering.application.port.driving.QuoteCheckoutUseCase;
import com.strideshop.ordering.infrastructure.restapi.uidto.QuoteCheckoutRequest;
import com.strideshop.ordering.infrastructure.restapi.uidto.response.CheckoutQuoteResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Checkout cho guest (M3). Giỏ định danh bằng cookie {@code cart_id} do module {@code cart} đặt
 * (CART-01); ở đây chỉ đọc giá trị, cookie sai định dạng coi như chưa có giỏ (BD-07).
 */
@Tag(name = "Checkout")
@RestController
@RequestMapping("/api/v1/checkout")
@RequiredArgsConstructor
public class CheckoutController {

    static final String CART_COOKIE = "cart_id";

    private final QuoteCheckoutUseCase quoteCheckout;

    @Operation(summary = "Tính thử tổng tiền của giỏ hiện tại: tạm tính, phí giao hàng, tổng")
    @PostMapping("/quote")
    public ResponseEntity<UIApiResponse<CheckoutQuoteResponse>> quote(
            @CookieValue(name = CART_COOKIE, required = false) String cartId,
            @Valid @RequestBody QuoteCheckoutRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                CheckoutQuoteResponse.from(
                                        quoteCheckout.quote(request.toCommand(parse(cartId))))));
    }

    private static UUID parse(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
