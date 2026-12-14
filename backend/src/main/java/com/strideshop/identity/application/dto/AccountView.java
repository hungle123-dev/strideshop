package com.strideshop.identity.application.dto;

import java.util.UUID;

import com.strideshop.identity.domain.model.Account;

/** Tài khoản nhìn từ ngoài module: chỉ kiểu thường, không có bản băm mật khẩu. */
public record AccountView(UUID id, String email, String role) {

    public static AccountView from(Account account) {
        return new AccountView(
                account.getId(), account.getEmail().value(), account.getRole().name());
    }
}
