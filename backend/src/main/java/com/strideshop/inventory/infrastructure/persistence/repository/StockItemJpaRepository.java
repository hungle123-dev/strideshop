package com.strideshop.inventory.infrastructure.persistence.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.strideshop.inventory.infrastructure.persistence.entity.StockItemJpaEntity;

public interface StockItemJpaRepository extends JpaRepository<StockItemJpaEntity, UUID> {}
