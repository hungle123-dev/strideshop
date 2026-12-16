package com.strideshop.catalog.infrastructure.persistence.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.strideshop.catalog.infrastructure.persistence.entity.CategoryJpaEntity;

public interface CategoryJpaRepository extends JpaRepository<CategoryJpaEntity, UUID> {

    Optional<CategoryJpaEntity> findBySlug(String slug);

    /**
     * Tăng {@code version} nếu vẫn là {@code version} đã đọc. Dòng bị khóa tới hết transaction, nên
     * người sửa thứ hai chờ ở đây rồi nhận 0. {@code clear}: bản đã nạp trước đó không còn đúng.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "UPDATE CategoryJpaEntity e SET e.version = e.version + 1, e.updatedAt = instant"
                    + " WHERE e.id = :id AND e.version = :version")
    int claim(UUID id, long version);
}
