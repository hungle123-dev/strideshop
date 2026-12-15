package com.strideshop.identity.infrastructure.restapi;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.strideshop.common.web.response.UIApiResponse;
import com.strideshop.identity.application.dto.SignedInView;
import com.strideshop.identity.application.port.driving.ForgotPasswordUseCase;
import com.strideshop.identity.application.port.driving.LoginUseCase;
import com.strideshop.identity.application.port.driving.LogoutUseCase;
import com.strideshop.identity.application.port.driving.RefreshSessionUseCase;
import com.strideshop.identity.application.port.driving.RegisterAccountUseCase;
import com.strideshop.identity.application.port.driving.ResetPasswordUseCase;
import com.strideshop.identity.domain.exception.SessionEndedException;
import com.strideshop.identity.infrastructure.restapi.uidto.ForgotPasswordRequest;
import com.strideshop.identity.infrastructure.restapi.uidto.LoginRequest;
import com.strideshop.identity.infrastructure.restapi.uidto.RegisterRequest;
import com.strideshop.identity.infrastructure.restapi.uidto.ResetPasswordRequest;
import com.strideshop.identity.infrastructure.restapi.uidto.response.AccountResponse;
import com.strideshop.identity.infrastructure.restapi.uidto.response.SignedInResponse;
import com.strideshop.identity.infrastructure.security.AllowedOrigins;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Auth")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final RegisterAccountUseCase registerAccount;
    private final LoginUseCase login;
    private final RefreshSessionUseCase refreshSession;
    private final LogoutUseCase logout;
    private final ForgotPasswordUseCase forgotPassword;
    private final ResetPasswordUseCase resetPassword;
    private final SessionCookies cookies;
    private final AllowedOrigins origins;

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

    @Operation(
            summary =
                    "Đăng nhập: trả access token (15 phút) và đặt cookie refresh_token (7 ngày)."
                            + " Sai email hay sai mật khẩu đều 401 INVALID_CREDENTIALS")
    @PostMapping("/login")
    public ResponseEntity<UIApiResponse<SignedInResponse>> login(
            @Valid @RequestBody LoginRequest request) {
        return signedIn(login.login(request.toCommand()));
    }

    @Operation(
            summary =
                    "Đổi cookie refresh_token lấy access token mới và cookie mới. 409"
                        + " REFRESH_RACED: tab khác vừa đổi, gọi lại là được. 401 SESSION_ENDED:"
                        + " phải đăng nhập lại")
    @PostMapping("/refresh")
    public ResponseEntity<UIApiResponse<SignedInResponse>> refresh(
            @Parameter(hidden = true)
                    @CookieValue(name = SessionCookies.REFRESH_TOKEN, required = false)
                    String refreshToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        origins.check(request);
        try {
            return signedIn(refreshSession.refresh(refreshToken));
        } catch (SessionEndedException e) {
            // REFRESH_RACED thì không được xóa: lúc đó trình duyệt đã giữ cookie mới của tab kia
            for (String cleared : cookies.clear()) {
                response.addHeader(HttpHeaders.SET_COOKIE, cleared);
            }
            throw e;
        }
    }

    @Operation(summary = "Đăng xuất: kết thúc phiên và xóa cookie. Chưa đăng nhập cũng trả 204")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Parameter(hidden = true)
                    @CookieValue(name = SessionCookies.REFRESH_TOKEN, required = false)
                    String refreshToken,
            HttpServletRequest request) {
        origins.check(request);
        logout.logout(refreshToken);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear()).build();
    }

    @Operation(
            summary =
                    "Quên mật khẩu: gửi link đặt lại (30 phút, dùng một lần) tới email nếu email có"
                            + " tài khoản. Luôn 202, có tài khoản hay không cũng vậy. Xin lại thì"
                            + " link cũ hết tác dụng")
    @PostMapping("/password/forgot")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        forgotPassword.requestReset(request.toEmail());
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).build();
    }

    @Operation(
            summary =
                    "Đặt mật khẩu mới bằng token trong link email, rồi đăng xuất mọi phiên của tài"
                        + " khoản (không đăng nhập luôn). 400 RESET_TOKEN_INVALID: link đã dùng,"
                        + " hết hạn hoặc đã có link mới hơn; 400 PASSWORD_TOO_COMMON")
    @PostMapping("/password/reset")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        resetPassword.reset(request.toCommand());
        // Phiên của trình duyệt này (nếu có) cũng vừa bị hủy: xóa luôn cookie, khỏi phải thử đổi.
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear()).build();
    }

    private ResponseEntity<UIApiResponse<SignedInResponse>> signedIn(SignedInView view) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookies.issue(view.refreshToken()))
                .body(UIApiResponse.of(SignedInResponse.from(view)));
    }
}
