package com.strideshop.identity.infrastructure.restapi.uidto;

import static com.strideshop.common.web.request.RequestChecks.accepts;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.strideshop.identity.application.dto.ResetPasswordCommand;
import com.strideshop.identity.domain.model.RawPassword;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Đặt lại mật khẩu (docs/06 §4.4). {@code token} là phần sau {@code #token=} của link trong email.
 * Mật khẩu mới theo đúng luật của {@link RegisterRequest}.
 */
public record ResetPasswordRequest(
        @NotBlank String token,
        @NotBlank @Schema(format = "password", minLength = RawPassword.MIN_LENGTH)
                String password) {

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = RegisterRequest.PASSWORD_RULE) boolean isPasswordValid() {
        return password == null || password.isBlank() || accepts(() -> new RawPassword(password));
    }

    public ResetPasswordCommand toCommand() {
        return new ResetPasswordCommand(token, new RawPassword(password));
    }

    /** Cả hai trường đều là bí mật. */
    @Override
    public String toString() {
        return "ResetPasswordRequest[***]";
    }
}
