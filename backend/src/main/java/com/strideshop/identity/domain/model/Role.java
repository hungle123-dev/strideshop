package com.strideshop.identity.domain.model;

/** Vai trò (docs/08 §2). Một tài khoản một vai trò; đăng ký qua API luôn là {@link #CUSTOMER}. */
public enum Role {
    CUSTOMER,
    STAFF,
    ADMIN
}
