package com.strideshop.identity.infrastructure.adapter;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.identity.application.port.driven.SessionRepositoryPort;
import com.strideshop.identity.domain.model.RefreshToken;
import com.strideshop.identity.domain.model.Session;
import com.strideshop.identity.infrastructure.persistence.entity.RefreshTokenJpaEntity;
import com.strideshop.identity.infrastructure.persistence.entity.SessionJpaEntity;
import com.strideshop.identity.infrastructure.persistence.repository.RefreshTokenJpaRepository;
import com.strideshop.identity.infrastructure.persistence.repository.SessionJpaRepository;

import lombok.RequiredArgsConstructor;

/**
 * {@code MANDATORY}: khóa dòng chỉ có nghĩa khi bên gọi đang giữ transaction. Tự mở ở đây thì khóa
 * được nhả ngay khi hàm trả về.
 */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class SessionPersistenceAdapter implements SessionRepositoryPort {

    private final SessionJpaRepository sessions;
    private final RefreshTokenJpaRepository tokens;

    @Override
    public void save(Session session) {
        SessionJpaEntity entity =
                sessions.findById(session.getId()).orElseGet(SessionJpaEntity::new);
        entity.setId(session.getId());
        entity.setAccountId(session.getAccountId());
        entity.setExpiresAt(session.getExpiresAt());
        entity.setRevokedAt(session.getRevokedAt());
        sessions.save(entity);
    }

    @Override
    public void save(RefreshToken token) {
        RefreshTokenJpaEntity entity =
                tokens.findById(token.getHash()).orElseGet(RefreshTokenJpaEntity::new);
        entity.setTokenHash(token.getHash());
        entity.setSessionId(token.getSessionId());
        entity.setUsedAt(token.getUsedAt());
        tokens.save(entity);
    }

    @Override
    public Optional<RefreshToken> findTokenForUpdate(String hash) {
        return tokens.findWithLockByTokenHash(hash)
                .map(
                        row ->
                                RefreshToken.builder()
                                        .hash(row.getTokenHash())
                                        .sessionId(row.getSessionId())
                                        .usedAt(row.getUsedAt())
                                        .build());
    }

    @Override
    public Optional<Session> findForUpdate(UUID sessionId) {
        return sessions.findWithLockById(sessionId)
                .map(
                        row ->
                                Session.builder()
                                        .id(row.getId())
                                        .accountId(row.getAccountId())
                                        .expiresAt(row.getExpiresAt())
                                        .revokedAt(row.getRevokedAt())
                                        .build());
    }

    @Override
    public int revokeAll(UUID accountId, Instant now) {
        return sessions.revokeAllOf(accountId, now);
    }
}
