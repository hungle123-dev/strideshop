package com.strideshop.identity.infrastructure.restapi.uidto.response;

import java.util.UUID;

import com.strideshop.identity.application.dto.AccountView;

public record AccountResponse(UUID id, String email, String role) {

    public static AccountResponse from(AccountView view) {
        return new AccountResponse(view.id(), view.email(), view.role());
    }
}
