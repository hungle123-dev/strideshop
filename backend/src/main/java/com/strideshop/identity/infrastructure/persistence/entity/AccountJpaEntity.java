package com.strideshop.identity.infrastructure.persistence.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.strideshop.common.jpa.entity.AuditEntity;
import com.strideshop.identity.domain.model.Role;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Bảng {@code identity.account} (V15). */
@Entity
@Table(name = "account", schema = "identity")
@Getter
@Setter
@NoArgsConstructor
public class AccountJpaEntity extends AuditEntity {

    @Id private UUID id;

    @Version private Long version;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Role role;
}
