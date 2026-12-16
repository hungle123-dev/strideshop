package com.strideshop.identity.application.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.strideshop.identity.application.dto.AccountView;
import com.strideshop.identity.application.port.driven.AccountRepositoryPort;
import com.strideshop.identity.application.port.driving.AccountQueryUseCase;
import com.strideshop.identity.domain.exception.LoginRequiredException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccountQueryService implements AccountQueryUseCase {

    private final AccountRepositoryPort accounts;

    @Override
    public AccountView get(UUID accountId) {
        return find(accountId).orElseThrow(LoginRequiredException::new);
    }

    @Override
    public Optional<AccountView> find(UUID accountId) {
        return accounts.findById(accountId).map(AccountView::from);
    }
}
