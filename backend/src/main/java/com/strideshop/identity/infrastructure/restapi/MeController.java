package com.strideshop.identity.infrastructure.restapi;

import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.identity.application.port.driving.AccountQueryUseCase;
import com.strideshop.identity.infrastructure.restapi.uidto.response.AccountResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Tài khoản của người đang gọi. Id lấy từ token đã kiểm chữ ký, không bao giờ từ tham số. */
@Tag(name = "Account")
@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class MeController {

    private final AccountQueryUseCase accounts;

    @Operation(summary = "Tài khoản đang đăng nhập")
    @SecurityRequirement(name = "accessToken")
    @GetMapping
    public ResponseEntity<UIApiResponse<AccountResponse>> me(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
        UUID accountId = UUID.fromString(accessToken.getSubject());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(UIApiResponse.of(AccountResponse.from(accounts.get(accountId))));
    }
}
