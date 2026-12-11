package com.strideshop.catalog.infrastructure.persistence.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.strideshop.catalog.infrastructure.persistence.entity.ProductJpaEntity;

public interface ProductJpaRepository extends JpaRepository<ProductJpaEntity, UUID> {

    Optional<ProductJpaEntity> findBySlug(String slug);

    @Query("SELECT c.product FROM ColorwayJpaEntity c WHERE c.code = :code")
    Optional<ProductJpaEntity> findByColorwayCode(String code);
}
