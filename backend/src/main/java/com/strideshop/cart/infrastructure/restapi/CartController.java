package com.strideshop.cart.infrastructure.restapi;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.ChangeCartItemCommand;
import com.strideshop.cart.application.dto.RemoveCartItemCommand;
import com.strideshop.cart.application.port.driving.AddCartItemUseCase;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.cart.application.port.driving.ChangeCartItemUseCase;
import com.strideshop.cart.application.port.driving.RemoveCartItemUseCase;
import com.strideshop.cart.infrastructure.restapi.uidto.AddCartItemRequest;
import com.strideshop.cart.infrastructure.restapi.uidto.ChangeCartItemRequest;
import com.strideshop.cart.infrastructure.restapi.uidto.response.CartCountResponse;
import com.strideshop.cart.infrastructure.restapi.uidto.response.CartResponse;
import com.strideshop.common.web.response.UIApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Giỏ guest (CART-01): giỏ định danh bằng cookie {@code cart_id}. Mọi response {@code no-store}:
 * giỏ là riêng của từng người, không cache ở trình duyệt hay proxy.
 */
@Tag(name = "Cart")
@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
public class CartController {

    private static final CacheControl NO_STORE = CacheControl.noStore();

    private final CartQueryUseCase cartQuery;
    private final AddCartItemUseCase addItem;
    private final ChangeCartItemUseCase changeItem;
    private final RemoveCartItemUseCase removeItem;
    private final CartCookie cookie;

    @Operation(summary = "Giỏ hiện tại; chưa có cookie hoặc cookie sai thì là giỏ rỗng")
    @GetMapping
    public ResponseEntity<UIApiResponse<CartResponse>> get(
            @CookieValue(name = CartCookie.NAME, required = false) String cartId) {
        return ok(cartQuery.get(cookie.read(cartId)));
    }

    @Operation(summary = "Số đơn vị trong giỏ cho mini-cart")
    @GetMapping("/count")
    public ResponseEntity<UIApiResponse<CartCountResponse>> count(
            @CookieValue(name = CartCookie.NAME, required = false) String cartId) {
        return ResponseEntity.ok()
                .cacheControl(NO_STORE)
                .body(
                        UIApiResponse.of(
                                new CartCountResponse(cartQuery.count(cookie.read(cartId)))));
    }

    @Operation(summary = "Thêm SKU vào giỏ (cộng dồn); lần đầu tạo giỏ và đặt cookie cart_id")
    @PostMapping("/items")
    public ResponseEntity<UIApiResponse<CartResponse>> add(
            @CookieValue(name = CartCookie.NAME, required = false) String cartId,
            @Valid @RequestBody AddCartItemRequest request) {
        CartView view = addItem.execute(request.toCommand(cookie.read(cartId)));
        return ResponseEntity.ok()
                .cacheControl(NO_STORE)
                .header(HttpHeaders.SET_COOKIE, cookie.issue(view.id()).toString())
                .body(UIApiResponse.of(CartResponse.from(view)));
    }

    @Operation(summary = "Đặt lại số lượng một dòng (1–5)")
    @PatchMapping("/items/{skuId}")
    public ResponseEntity<UIApiResponse<CartResponse>> change(
            @CookieValue(name = CartCookie.NAME, required = false) String cartId,
            @PathVariable UUID skuId,
            @Valid @RequestBody ChangeCartItemRequest request) {
        return ok(
                changeItem.execute(
                        new ChangeCartItemCommand(cookie.read(cartId), skuId, request.quantity())));
    }

    @Operation(summary = "Xóa một dòng khỏi giỏ")
    @DeleteMapping("/items/{skuId}")
    public ResponseEntity<UIApiResponse<CartResponse>> remove(
            @CookieValue(name = CartCookie.NAME, required = false) String cartId,
            @PathVariable UUID skuId) {
        return ok(removeItem.execute(new RemoveCartItemCommand(cookie.read(cartId), skuId)));
    }

    private ResponseEntity<UIApiResponse<CartResponse>> ok(CartView view) {
        return ResponseEntity.ok()
                .cacheControl(NO_STORE)
                .body(UIApiResponse.of(CartResponse.from(view)));
    }
}
