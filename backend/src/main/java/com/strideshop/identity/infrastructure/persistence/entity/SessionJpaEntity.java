package com.strideshop.identity.infrastructure.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.strideshop.common.jpa.entity.AuditEntity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bảng {@code identity.session} (V16). Không có cột {@code version}: mọi lần sửa đều khóa dòng
 * trước ({@code findForUpdate}), nên không có ghi đè để phát hiện.
 */
@Entity
@Table(name = "session", schema = "identity")
@Getter
@Setter
@NoArgsConstructor
public class SessionJpaEntity extends AuditEntity {

    @Id private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;
}
