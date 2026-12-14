package com.strideshop.cart.infrastructure.persistence.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.strideshop.cart.infrastructure.persistence.entity.CartJpaEntity;

public interface CartJpaRepository extends JpaRepository<CartJpaEntity, UUID> {

    Optional<CartJpaEntity> findByCustomerId(UUID customerId);

    /** Giữ dòng {@code cart} tới hết transaction; chỉ khóa, không đọc lại dữ liệu. */
    @Query(value = "SELECT c.id FROM cart.cart c WHERE c.id = :id FOR UPDATE", nativeQuery = true)
    Optional<UUID> lockRow(@Param("id") UUID id);
}
