package com.strideshop.identity.infrastructure.restapi.uidto;

import static com.strideshop.common.web.request.RequestChecks.accepts;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.strideshop.common.domain.model.Email;

import io.swagger.v3.oas.annotations.media.Schema;

/** Quên mật khẩu (docs/06 §4.4). Cùng luật email với {@link RegisterRequest}. */
public record ForgotPasswordRequest(@NotBlank @Schema(format = "email") String email) {

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "email is not a valid address") boolean isEmailValid() {
        return email == null || email.isBlank() || accepts(() -> new Email(email));
    }

    public Email toEmail() {
        return new Email(email);
    }

    @Override
    public String toString() {
        return "ForgotPasswordRequest[***]";
    }
}
