package com.strideshop.cart.infrastructure.restapi;

import java.security.Principal;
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

import com.strideshop.cart.application.dto.CartOwner;
import com.strideshop.cart.application.dto.CartView;
import com.strideshop.cart.application.dto.ChangeCartItemCommand;
import com.strideshop.cart.application.dto.MergeCartCommand;
import com.strideshop.cart.application.dto.MergedCartView;
import com.strideshop.cart.application.dto.RemoveCartItemCommand;
import com.strideshop.cart.application.port.driving.AddCartItemUseCase;
import com.strideshop.cart.application.port.driving.CartQueryUseCase;
import com.strideshop.cart.application.port.driving.ChangeCartItemUseCase;
import com.strideshop.cart.application.port.driving.MergeCartUseCase;
import com.strideshop.cart.application.port.driving.RemoveCartItemUseCase;
import com.strideshop.cart.infrastructure.restapi.uidto.AddCartItemRequest;
import com.strideshop.cart.infrastructure.restapi.uidto.ChangeCartItemRequest;
import com.strideshop.cart.infrastructure.restapi.uidto.response.CartCountResponse;
import com.strideshop.cart.infrastructure.restapi.uidto.response.CartResponse;
import com.strideshop.cart.infrastructure.restapi.uidto.response.MergedCartResponse;
import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.response.UIApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Giỏ hàng: đã đăng nhập thì là giỏ của tài khoản (CART-05), chưa thì giỏ định danh bằng cookie
 * {@code cart_id} (CART-01). Mọi response {@code no-store}: giỏ là riêng của từng người, không
 * cache ở trình duyệt hay proxy.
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
    private final MergeCartUseCase mergeCart;
    private final CartCookie cookie;

    @Operation(summary = "Giỏ hiện tại; chưa có cookie hoặc cookie sai thì là giỏ rỗng")
    @GetMapping
    public ResponseEntity<UIApiResponse<CartResponse>> get(
            Principal caller,
            @CookieValue(name = CartCookie.NAME, required = false) String cartId) {
        return ok(cartQuery.get(owner(caller, cartId)));
    }

    @Operation(summary = "Số đơn vị trong giỏ cho mini-cart")
    @GetMapping("/count")
    public ResponseEntity<UIApiResponse<CartCountResponse>> count(
            Principal caller,
            @CookieValue(name = CartCookie.NAME, required = false) String cartId) {
        return ResponseEntity.ok()
                .cacheControl(NO_STORE)
                .body(
                        UIApiResponse.of(
                                new CartCountResponse(cartQuery.count(owner(caller, cartId)))));
    }

    @Operation(summary = "Thêm SKU vào giỏ; lần đầu tạo giỏ, khách vãng lai nhận cookie cart_id")
    @PostMapping("/items")
    public ResponseEntity<UIApiResponse<CartResponse>> add(
            Principal caller,
            @CookieValue(name = CartCookie.NAME, required = false) String cartId,
            @Valid @RequestBody AddCartItemRequest request) {
        CartOwner owner = owner(caller, cartId);
        CartView view = addItem.execute(request.toCommand(owner));
        if (owner.isSignedIn()) {
            return ok(view); // giỏ tìm theo tài khoản, không cần cookie
        }
        return ResponseEntity.ok()
                .cacheControl(NO_STORE)
                .header(HttpHeaders.SET_COOKIE, cookie.issue(view.id()).toString())
                .body(UIApiResponse.of(CartResponse.from(view)));
    }

    @Operation(
            summary =
                    "Đưa giỏ lúc chưa đăng nhập (cookie cart_id) vào giỏ của tài khoản rồi xóa"
                            + " cookie. Gọi lại không cộng thêm")
    @SecurityRequirement(name = "accessToken")
    @PostMapping("/merge")
    public ResponseEntity<UIApiResponse<MergedCartResponse>> merge(
            Principal caller,
            @CookieValue(name = CartCookie.NAME, required = false) String cartId) {
        MergedCartView merged =
                mergeCart.merge(
                        new MergeCartCommand(SignedInAccount.idOf(caller), cookie.read(cartId)));
        return ResponseEntity.ok()
                .cacheControl(NO_STORE)
                .header(HttpHeaders.SET_COOKIE, cookie.clear().toString())
                .body(UIApiResponse.of(MergedCartResponse.from(merged)));
    }

    @Operation(summary = "Đặt lại số lượng một dòng (1–5)")
    @PatchMapping("/items/{skuId}")
    public ResponseEntity<UIApiResponse<CartResponse>> change(
            Principal caller,
            @CookieValue(name = CartCookie.NAME, required = false) String cartId,
            @PathVariable UUID skuId,
            @Valid @RequestBody ChangeCartItemRequest request) {
        return ok(
                changeItem.execute(
                        new ChangeCartItemCommand(
                                owner(caller, cartId), skuId, request.quantity())));
    }

    @Operation(summary = "Xóa một dòng khỏi giỏ")
    @DeleteMapping("/items/{skuId}")
    public ResponseEntity<UIApiResponse<CartResponse>> remove(
            Principal caller,
            @CookieValue(name = CartCookie.NAME, required = false) String cartId,
            @PathVariable UUID skuId) {
        return ok(removeItem.execute(new RemoveCartItemCommand(owner(caller, cartId), skuId)));
    }

    private CartOwner owner(Principal caller, String cartId) {
        return new CartOwner(SignedInAccount.idOf(caller), cookie.read(cartId));
    }

    private ResponseEntity<UIApiResponse<CartResponse>> ok(CartView view) {
        return ResponseEntity.ok()
                .cacheControl(NO_STORE)
                .body(UIApiResponse.of(CartResponse.from(view)));
    }
}
