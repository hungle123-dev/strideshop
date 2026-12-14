package com.strideshop.identity.infrastructure.adapter;

import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.common.domain.model.Email;
import com.strideshop.common.jpa.ConstraintViolations;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.domain.exception.EmailTakenException;
import com.strideshop.identity.domain.model.Account;
import com.strideshop.identity.infrastructure.persistence.entity.AccountJpaEntity;
import com.strideshop.identity.infrastructure.persistence.repository.AccountJpaRepository;

import lombok.RequiredArgsConstructor;

/** Lưu {@link Account}: tự map entity ↔ domain, không class mapper. */
@Component
@RequiredArgsConstructor
public class AccountPersistenceAdapter implements AccountRepositoryPort {

    private static final String EMAIL_CONSTRAINT = "uk_account_email";

    private final AccountJpaRepository accounts;

    @Override
    @Transactional
    public Account save(Account account) {
        AccountJpaEntity entity =
                accounts.findById(account.getId()).orElseGet(AccountJpaEntity::new);
        entity.setId(account.getId());
        entity.setEmail(account.getEmail().value());
        entity.setPasswordHash(account.getPasswordHash());
        entity.setRole(account.getRole());
        try {
            // Flush ngay để lỗi trùng email hiện ra ở đây, không phải lúc commit.
            return toDomain(accounts.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            if (ConstraintViolations.isViolationOf(e, EMAIL_CONSTRAINT)) {
                throw new EmailTakenException();
            }
            throw e;
        }
    }

    @Override
    public boolean existsByEmail(Email email) {
        return accounts.existsByEmail(email.value());
    }

    @Override
    public Optional<Account> findByEmail(Email email) {
        return accounts.findByEmail(email.value()).map(AccountPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return accounts.findById(id).map(AccountPersistenceAdapter::toDomain);
    }

    private static Account toDomain(AccountJpaEntity entity) {
        return Account.builder()
                .id(entity.getId())
                .email(new Email(entity.getEmail()))
                .passwordHash(entity.getPasswordHash())
                .role(entity.getRole())
                .build();
    }
}
