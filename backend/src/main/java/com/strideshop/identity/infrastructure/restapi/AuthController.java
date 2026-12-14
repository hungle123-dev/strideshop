package com.strideshop.identity.infrastructure.restapi;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.identity.application.port.driving.RegisterAccountUseCase;
import com.strideshop.identity.infrastructure.restapi.uidto.RegisterRequest;
import com.strideshop.identity.infrastructure.restapi.uidto.response.AccountResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Auth")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final RegisterAccountUseCase registerAccount;

    @Operation(
            summary =
                    "Đăng ký tài khoản khách hàng. Email đã có tài khoản thì 409 EMAIL_TAKEN; mật"
                            + " khẩu quá phổ biến thì 400 PASSWORD_TOO_COMMON. Đăng ký xong chưa"
                            + " đăng nhập")
    @PostMapping("/register")
    public ResponseEntity<UIApiResponse<AccountResponse>> register(
            @Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(
                        UIApiResponse.of(
                                AccountResponse.from(
                                        registerAccount.execute(request.toCommand()))));
    }
}
