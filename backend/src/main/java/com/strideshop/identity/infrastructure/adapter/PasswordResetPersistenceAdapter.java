package com.strideshop.identity.infrastructure.adapter;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.identity.application.port.driven.PasswordResetRepositoryPort;
import com.strideshop.identity.domain.model.PasswordReset;
import com.strideshop.identity.infrastructure.persistence.entity.PasswordResetJpaEntity;
import com.strideshop.identity.infrastructure.persistence.repository.PasswordResetJpaRepository;

import lombok.RequiredArgsConstructor;

/** Lưu {@link PasswordReset}: tự map entity ↔ domain, không class mapper. */
@Component
@RequiredArgsConstructor
public class PasswordResetPersistenceAdapter implements PasswordResetRepositoryPort {

    private final PasswordResetJpaRepository resets;

    @Override
    @Transactional
    public void replace(PasswordReset reset) {
        resets.upsert(reset.getAccountId(), reset.getTokenHash(), reset.getExpiresAt());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PasswordReset> findByTokenHash(String tokenHash) {
        return resets.findByTokenHash(tokenHash).map(PasswordResetPersistenceAdapter::toDomain);
    }

    /** {@code MANDATORY}: tự mở transaction ở đây thì khóa được nhả ngay khi hàm trả về. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<PasswordReset> findByTokenHashForUpdate(String tokenHash) {
        return resets.findWithLockByTokenHash(tokenHash)
                .map(PasswordResetPersistenceAdapter::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void save(PasswordReset reset) {
        PasswordResetJpaEntity entity = resets.findById(reset.getAccountId()).orElseThrow();
        entity.setTokenHash(reset.getTokenHash());
        entity.setExpiresAt(reset.getExpiresAt());
        entity.setUsedAt(reset.getUsedAt());
        resets.save(entity);
    }

    private static PasswordReset toDomain(PasswordResetJpaEntity entity) {
        return PasswordReset.builder()
                .accountId(entity.getAccountId())
                .tokenHash(entity.getTokenHash())
                .expiresAt(entity.getExpiresAt())
                .usedAt(entity.getUsedAt())
                .build();
    }
}
