package com.strideshop.identity.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bảng {@code identity.password_reset} (V21), một dòng mỗi tài khoản. Không có cột {@code version}:
 * dùng link thì khóa dòng trước, còn xin link mới thì ghi đè cả dòng bằng {@code ON CONFLICT}, nên
 * không có ghi đè ngầm để phát hiện.
 */
@Entity
@Table(name = "password_reset", schema = "identity")
@Getter
@Setter
@NoArgsConstructor
public class PasswordResetJpaEntity {

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    @Column(name = "token_hash", nullable = false)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;
}
