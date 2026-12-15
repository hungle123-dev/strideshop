package com.strideshop.customer.infrastructure.restapi;

import java.security.Principal;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.SignedInAccount;
import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.customer.application.dto.AddressBookView;
import com.strideshop.customer.application.dto.RemoveAddressCommand;
import com.strideshop.customer.application.port.driving.AddAddressUseCase;
import com.strideshop.customer.application.port.driving.AddressBookQueryUseCase;
import com.strideshop.customer.application.port.driving.EditAddressUseCase;
import com.strideshop.customer.application.port.driving.RemoveAddressUseCase;
import com.strideshop.customer.infrastructure.restapi.uidto.AddressRequest;
import com.strideshop.customer.infrastructure.restapi.uidto.response.AddressBookResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Sổ địa chỉ của tài khoản đang đăng nhập (CUS-01, FR-ACC-05). Chủ sổ lấy từ access token, không
 * bao giờ từ tham số; địa chỉ của người khác là 404 như không có. Mọi thao tác trả cả sổ.
 */
@Tag(name = "Address book")
@SecurityRequirement(name = "accessToken")
@RestController
@RequestMapping("/api/v1/me/addresses")
@RequiredArgsConstructor
public class AddressBookController {

    private final AddressBookQueryUseCase query;
    private final AddAddressUseCase add;
    private final EditAddressUseCase edit;
    private final RemoveAddressUseCase remove;

    @Operation(summary = "Sổ địa chỉ của tôi, địa chỉ mặc định đứng đầu")
    @GetMapping
    public ResponseEntity<UIApiResponse<AddressBookResponse>> getAddressBook(Principal caller) {
        return ok(HttpStatus.OK, query.get(SignedInAccount.idOf(caller)));
    }

    @Operation(
            summary =
                    "Thêm địa chỉ (tối đa 10, đầy thì 409 ADDRESS_BOOK_FULL); địa chỉ đầu tiên"
                            + " luôn thành mặc định")
    @PostMapping
    public ResponseEntity<UIApiResponse<AddressBookResponse>> addAddress(
            Principal caller, @Valid @RequestBody AddressRequest request) {
        return ok(
                HttpStatus.CREATED,
                add.execute(request.toAddCommand(SignedInAccount.idOf(caller))));
    }

    @Operation(summary = "Sửa một địa chỉ, makeDefault: true để đặt làm mặc định")
    @PutMapping("/{addressId}")
    public ResponseEntity<UIApiResponse<AddressBookResponse>> editAddress(
            Principal caller,
            @PathVariable UUID addressId,
            @Valid @RequestBody AddressRequest request) {
        return ok(
                HttpStatus.OK,
                edit.execute(request.toEditCommand(SignedInAccount.idOf(caller), addressId)));
    }

    @Operation(
            summary =
                    "Xoá một địa chỉ; xoá địa chỉ mặc định thì địa chỉ cũ nhất còn lại thành mặc"
                            + " định")
    @DeleteMapping("/{addressId}")
    public ResponseEntity<UIApiResponse<AddressBookResponse>> removeAddress(
            Principal caller, @PathVariable UUID addressId) {
        return ok(
                HttpStatus.OK,
                remove.execute(new RemoveAddressCommand(SignedInAccount.idOf(caller), addressId)));
    }

    private static ResponseEntity<UIApiResponse<AddressBookResponse>> ok(
            HttpStatus status, AddressBookView view) {
        return ResponseEntity.status(status)
                .cacheControl(CacheControl.noStore())
                .body(UIApiResponse.of(AddressBookResponse.from(view)));
    }
}
