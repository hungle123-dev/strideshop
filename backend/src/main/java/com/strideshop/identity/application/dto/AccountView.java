package com.strideshop.identity.application.dto;

import java.util.UUID;

/** Tài khoản nhìn từ ngoài module: chỉ kiểu thường, không có bản băm mật khẩu. */
public record AccountView(UUID id, String email, String role) {}
