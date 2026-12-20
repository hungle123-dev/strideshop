package com.strideshop.cart.infrastructure.restapi;

import java.security.Principal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.cart.application.dto.WishlistItemCommand;
import com.strideshop.cart.application.port.driving.AddWishlistItemUseCase;
import com.strideshop.cart.application.port.driving.MergeWishlistUseCase;
import com.strideshop.cart.application.port.driving.RemoveWishlistItemUseCase;
import com.strideshop.cart.application.port.driving.WishlistQueryUseCase;
import com.strideshop.cart.infrastructure.restapi.uidto.MergeWishlistRequest;
import com.strideshop.cart.infrastructure.restapi.uidto.response.WishlistResponse;
import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.response.UIApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Wishlist")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/v1/me/wishlist")
@RequiredArgsConstructor
public class WishlistController {
    private final WishlistQueryUseCase wishlist;
    private final AddWishlistItemUseCase addItem;
    private final RemoveWishlistItemUseCase removeItem;
    private final MergeWishlistUseCase merge;

    @Operation(summary = "Các phối màu yêu thích của tôi, mới lưu trước, kể cả hàng đã ngừng bán")
    @GetMapping
    public ResponseEntity<UIApiResponse<WishlistResponse>> getWishlist(Principal caller) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                WishlistResponse.from(wishlist.get(SignedInAccount.idOf(caller)))));
    }

    @Operation(summary = "Lưu một phối màu đang bán. Lưu lại không tạo bản sao")
    @PutMapping("/{colorwayCode}")
    public ResponseEntity<Void> saveFavourite(
            Principal caller,
            @PathVariable @Pattern(regexp = "[A-Z0-9]{4,12}") String colorwayCode) {
        addItem.execute(new WishlistItemCommand(SignedInAccount.idOf(caller), colorwayCode));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Bỏ yêu thích, kể cả khi phối màu đã ngừng bán")
    @DeleteMapping("/{colorwayCode}")
    public ResponseEntity<Void> removeFavourite(
            Principal caller,
            @PathVariable @Pattern(regexp = "[A-Z0-9]{4,12}") String colorwayCode) {
        removeItem.execute(new WishlistItemCommand(SignedInAccount.idOf(caller), colorwayCode));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Gộp tối đa 100 mã yêu thích từ trình duyệt vào tài khoản, bỏ mã lạ")
    @PostMapping("/merge")
    public ResponseEntity<Void> mergeWishlist(
            Principal caller, @Valid @RequestBody MergeWishlistRequest request) {
        merge.execute(request.toCommand(SignedInAccount.idOf(caller)));
        return ResponseEntity.noContent().build();
    }
}
