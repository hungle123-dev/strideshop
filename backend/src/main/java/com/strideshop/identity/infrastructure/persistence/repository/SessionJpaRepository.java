package com.strideshop.identity.infrastructure.persistence.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.strideshop.identity.infrastructure.persistence.entity.SessionJpaEntity;

public interface SessionJpaRepository extends JpaRepository<SessionJpaEntity, UUID> {

    /** {@code SELECT … FOR UPDATE}: giữ dòng tới hết transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SessionJpaEntity> findWithLockById(UUID id);

    /**
     * {@code UPDATE} khóa từng dòng nó sửa, như {@link #findWithLockById}. Viết SQL vì JPQL bulk
     * update không chạm tới {@code @UpdateTimestamp}.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value =
                    """
                    UPDATE identity.session SET revoked_at = :now, updated_at = :now
                    WHERE account_id = :accountId AND revoked_at IS NULL
                    """,
            nativeQuery = true)
    int revokeAllOf(UUID accountId, Instant now);
}
