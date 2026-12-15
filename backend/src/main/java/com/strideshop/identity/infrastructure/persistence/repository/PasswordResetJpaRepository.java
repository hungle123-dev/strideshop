package com.strideshop.identity.infrastructure.persistence.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.strideshop.identity.infrastructure.persistence.entity.PasswordResetJpaEntity;

public interface PasswordResetJpaRepository extends JpaRepository<PasswordResetJpaEntity, UUID> {

    Optional<PasswordResetJpaEntity> findByTokenHash(String tokenHash);

    /** {@code SELECT … FOR UPDATE}: giữ dòng tới hết transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordResetJpaEntity> findWithLockByTokenHash(String tokenHash);

    /**
     * Một câu lệnh thay cho "đọc, chưa có thì thêm": hai request cùng lúc của một tài khoản đều
     * thấy "chưa có" rồi cùng thêm, request sau vỡ khóa chính. {@code ON CONFLICT} để PostgreSQL
     * xếp hàng hai lần ghi, lần sau thắng.
     */
    @Modifying
    @Query(
            value =
                    """
                    INSERT INTO identity.password_reset (account_id, token_hash, expires_at, used_at)
                    VALUES (:accountId, :tokenHash, :expiresAt, NULL)
                    ON CONFLICT (account_id) DO UPDATE
                      SET token_hash = EXCLUDED.token_hash,
                          expires_at = EXCLUDED.expires_at,
                          used_at = NULL
                    """,
            nativeQuery = true)
    void upsert(UUID accountId, String tokenHash, Instant expiresAt);
}
