package com.strideshop.identity.infrastructure.persistence.repository;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.strideshop.identity.infrastructure.persistence.entity.SessionJpaEntity;

public interface SessionJpaRepository extends JpaRepository<SessionJpaEntity, UUID> {

    /** {@code SELECT … FOR UPDATE}: giữ dòng tới hết transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SessionJpaEntity> findWithLockById(UUID id);
}
