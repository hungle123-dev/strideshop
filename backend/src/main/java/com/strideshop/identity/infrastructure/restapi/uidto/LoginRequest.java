package com.strideshop.identity.infrastructure.restapi.uidto;

import static com.strideshop.common.web.request.RequestChecks.accepts;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.strideshop.common.domain.model.Email;
import com.strideshop.identity.application.dto.LoginCommand;
import com.strideshop.identity.domain.model.RawPassword;

import io.swagger.v3.oas.annotations.media.Schema;

/** Cùng luật định dạng với {@link RegisterRequest}: không đúng định dạng thì chắc chắn sai. */
public record LoginRequest(
        @NotBlank @Schema(format = "email") String email,
        @NotBlank @Schema(format = "password") String password) {

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "email is not a valid address") boolean isEmailValid() {
        return email == null || email.isBlank() || accepts(() -> new Email(email));
    }

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = RegisterRequest.PASSWORD_RULE) boolean isPasswordValid() {
        return password == null || password.isBlank() || accepts(() -> new RawPassword(password));
    }

    public LoginCommand toCommand() {
        return new LoginCommand(new Email(email), new RawPassword(password));
    }

    @Override
    public String toString() {
        return "LoginRequest[***]";
    }
}
