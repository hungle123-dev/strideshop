package com.strideshop.catalog.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.strideshop.catalog.infrastructure.persistence.entity.ProductJpaEntity;

public interface ProductJpaRepository extends JpaRepository<ProductJpaEntity, UUID> {

    @Query(
            "SELECT c.code FROM ColorwayJpaEntity c WHERE c.code IN :codes AND c.product.releasedAt"
                    + " IS NOT NULL")
    List<String> releasedCodes(List<String> codes);

    Optional<ProductJpaEntity> findBySlug(String slug);

    @Query("SELECT c.product FROM ColorwayJpaEntity c WHERE c.code = :code")
    Optional<ProductJpaEntity> findByColorwayCode(String code);

    @Query("SELECT c.product.id FROM ColorwayJpaEntity c WHERE c.id = :colorwayId")
    Optional<UUID> findIdByColorwayId(UUID colorwayId);

    @Query("SELECT s.colorway.product.id FROM SkuJpaEntity s WHERE s.id = :skuId")
    Optional<UUID> findIdBySkuId(UUID skuId);

    /**
     * Tăng {@code version} nếu vẫn là {@code version} đã đọc. Dòng bị khóa tới hết transaction, nên
     * người sửa thứ hai chờ ở đây rồi nhận 0. {@code clear}: bản đã nạp trước đó không còn đúng.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "UPDATE ProductJpaEntity e SET e.version = e.version + 1, e.updatedAt = instant,"
                    + " e.updatedBy = :editorId"
                    + " WHERE e.id = :id AND e.version = :version")
    int claim(UUID id, long version, UUID editorId);
}
