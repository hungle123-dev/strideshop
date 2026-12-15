package com.strideshop.cart.infrastructure.persistence.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.strideshop.cart.infrastructure.persistence.entity.CartJpaEntity;

public interface CartJpaRepository extends JpaRepository<CartJpaEntity, UUID> {

    Optional<CartJpaEntity> findByCustomerId(UUID customerId);

    /**
     * Giỏ cùng các dòng trong <b>một</b> câu SELECT (LEFT JOIN {@code cart_line}). Đọc dòng bằng
     * câu thứ hai như {@code findById} thì giữa hai câu, request khác có thể đã sửa giỏ và commit:
     * {@code version} của câu đầu không còn là phiên bản của các dòng câu sau (ORD-11).
     */
    @EntityGraph(attributePaths = "lines")
    Optional<CartJpaEntity> findWithLinesById(UUID id);

    /** Giữ dòng {@code cart} tới hết transaction; chỉ khóa, không đọc lại dữ liệu. */
    @Query(value = "SELECT c.id FROM cart.cart c WHERE c.id = :id FOR UPDATE", nativeQuery = true)
    Optional<UUID> lockRow(@Param("id") UUID id);
}
