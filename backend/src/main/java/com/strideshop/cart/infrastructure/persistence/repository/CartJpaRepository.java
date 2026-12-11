package com.strideshop.cart.infrastructure.persistence.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.strideshop.cart.infrastructure.persistence.entity.CartJpaEntity;

public interface CartJpaRepository extends JpaRepository<CartJpaEntity, UUID> {}
