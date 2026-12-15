package com.strideshop.identity.domain.model;

import java.util.UUID;

import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.model.Email;
import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Tài khoản đăng nhập, cho cả khách lẫn nhân viên (ADR-0011). Chỉ giữ bản băm của mật khẩu: domain
 * không bao giờ thấy lại mật khẩu gốc. Module khác tham chiếu bằng {@link #getId()}.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Account extends AggregateRoot<UUID> {

    private UUID id;
    private Email email;
    private String passwordHash;
    private Role role;

    @Builder
    private static Account rehydrate(UUID id, Email email, String passwordHash, Role role) {
        Account account = new Account();
        account.id = id;
        account.email = email;
        account.passwordHash = passwordHash;
        account.role = role;
        return account;
    }

    /** Khách tự đăng ký (FR-ACC-01): luôn là {@link Role#CUSTOMER}, không nhận vai trò từ ngoài. */
    public static Account registerCustomer(Email email, String passwordHash) {
        return create(email, passwordHash, Role.CUSTOMER);
    }

    /**
     * Nhân viên hoặc quản trị; chỉ tạo được từ cấu hình lúc khởi động (M4 plan D-14, M5 plan D-8).
     * Không nhận {@link Role#CUSTOMER}: khách chỉ có qua {@link #registerCustomer}.
     */
    public static Account staff(Email email, String passwordHash, Role role) {
        Preconditions.requireNonNull(role, "role");
        if (role == Role.CUSTOMER) {
            throw new IllegalArgumentException("role must be STAFF or ADMIN");
        }
        return create(email, passwordHash, role);
    }

    /** Quên mật khẩu (FR-ACC-04): bên gọi lo thu hồi các phiên đang mở bằng mật khẩu cũ. */
    public void changePassword(String newPasswordHash) {
        Preconditions.requireNotBlank(newPasswordHash, "newPasswordHash");
        passwordHash = newPasswordHash;
    }

    private static Account create(Email email, String passwordHash, Role role) {
        Preconditions.requireNonNull(email, "email");
        Preconditions.requireNotBlank(passwordHash, "passwordHash");
        return Account.builder()
                .id(UUID.randomUUID())
                .email(email)
                .passwordHash(passwordHash)
                .role(role)
                .build();
    }
}
