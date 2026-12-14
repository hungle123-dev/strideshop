package com.strideshop.identity.infrastructure.persistence.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.strideshop.identity.infrastructure.persistence.entity.AccountJpaEntity;

public interface AccountJpaRepository extends JpaRepository<AccountJpaEntity, UUID> {

    boolean existsByEmail(String email);

    Optional<AccountJpaEntity> findByEmail(String email);
}
