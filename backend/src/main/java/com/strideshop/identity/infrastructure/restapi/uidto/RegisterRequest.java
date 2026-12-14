package com.strideshop.identity.infrastructure.restapi.uidto;

import static com.strideshop.common.web.request.RequestChecks.accepts;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.application.dto.RegisterAccountCommand;
import com.strideshop.identity.domain.model.RawPassword;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Đăng ký (docs/06 §4.4). Không nhận vai trò. Luật của email và mật khẩu nằm ở {@link Email} và
 * {@link RawPassword}, ở đây chỉ gọi thử.
 *
 * <p>Kiểm bằng {@code @AssertTrue} thay vì {@code @Size} trên {@code password}: lỗi của
 * {@code @Size} kèm giá trị bị từ chối, tức là mật khẩu, và có thể đi vào log.
 */
public record RegisterRequest(
        @NotBlank @Schema(format = "email") String email,
        @NotBlank @Schema(format = "password", minLength = RawPassword.MIN_LENGTH)
                String password) {

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "email is not a valid address") boolean isEmailValid() {
        return email == null || email.isBlank() || accepts(() -> new Email(email));
    }

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(
            message =
                    "password must have at least "
                            + RawPassword.MIN_LENGTH
                            + " characters and at most "
                            + RawPassword.MAX_BYTES
                            + " bytes")
    boolean isPasswordValid() {
        return password == null || password.isBlank() || accepts(() -> new RawPassword(password));
    }

    public RegisterAccountCommand toCommand() {
        return new RegisterAccountCommand(new Email(email), new RawPassword(password));
    }

    /** Record in mọi trường ra: che lại để request có bị log cũng không lộ mật khẩu. */
    @Override
    public String toString() {
        return "RegisterRequest[***]";
    }
}
