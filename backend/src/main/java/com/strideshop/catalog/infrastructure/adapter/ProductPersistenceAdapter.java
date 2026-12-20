package com.strideshop.catalog.infrastructure.adapter;

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.strideshop.catalog.application.port.driven.ProductRepositoryPort;
import com.strideshop.catalog.domain.exception.DuplicateColorwayException;
import com.strideshop.catalog.domain.exception.ProductSlugTakenException;
import com.strideshop.catalog.domain.model.Colorway;
import com.strideshop.catalog.domain.model.Product;
import com.strideshop.catalog.domain.model.Size;
import com.strideshop.catalog.domain.model.Sku;
import com.strideshop.catalog.infrastructure.persistence.entity.ColorwayJpaEntity;
import com.strideshop.catalog.infrastructure.persistence.entity.ProductJpaEntity;
import com.strideshop.catalog.infrastructure.persistence.entity.SkuJpaEntity;
import com.strideshop.catalog.infrastructure.persistence.repository.ProductJpaRepository;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.jpa.ConstraintViolations;

import lombok.RequiredArgsConstructor;

/**
 * Lưu {@link Product} xuống {@code catalog.product} và các bảng con. Dòng con được đồng bộ theo id
 * (sửa tại chỗ, thêm dòng mới, xoá dòng không còn) để Hibernate chỉ ghi những dòng thật sự đổi.
 */
@Component
@RequiredArgsConstructor
public class ProductPersistenceAdapter implements ProductRepositoryPort {

    private final ProductJpaRepository products;

    @Override
    public List<String> releasedCodes(List<String> codes) {
        return products.releasedCodes(codes);
    }

    @Override
    @Transactional
    public Product save(Product product) {
        ProductJpaEntity entity =
                products.findById(product.getId()).orElseGet(ProductJpaEntity::new);
        apply(product, entity);
        try {
            // Flush ngay để lỗi trùng mã hiện ra ở đây, và để version trả về là bản vừa ghi.
            return toDomain(products.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            if (ConstraintViolations.isViolationOf(e, "uk_product_slug")) {
                throw new ProductSlugTakenException(product.getSlug());
            }
            if (ConstraintViolations.isViolationOf(e, "uk_colorway_code")) {
                throw new DuplicateColorwayException();
            }
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findById(UUID id) {
        return products.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Product> claimForEdit(UUID id, long version, UUID editorId) {
        boolean claimed = products.claim(id, version, editorId) == 1;
        Optional<Product> stored = findById(id);
        if (!claimed && stored.isPresent()) {
            throw new OptimisticLockingFailureException(
                    "Product " + id + " is no longer at version " + version);
        }
        return stored;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findIdByColorwayId(UUID colorwayId) {
        return products.findIdByColorwayId(colorwayId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findIdBySkuId(UUID skuId) {
        return products.findIdBySkuId(skuId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findBySlug(String slug) {
        return products.findBySlug(slug).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findByColorwayCode(String colorwayCode) {
        return products.findByColorwayCode(colorwayCode).map(this::toDomain);
    }

    // ---- domain → entity ----

    private void apply(Product product, ProductJpaEntity entity) {
        entity.setId(product.getId());
        entity.setSlug(product.getSlug());
        entity.setName(product.getName());
        entity.setDescription(product.getDescription());
        entity.setLine(product.getLine());
        entity.setGender(product.getGender());
        entity.setCategoryId(product.getCategoryId());
        entity.setAttributes(product.getAttributes());
        entity.setPromotionExcluded(product.isPromotionExcluded());
        entity.setStatus(product.getStatus());
        entity.setReleasedAt(product.getReleasedAt());

        List<Colorway> colorways = product.getColorways();
        Map<UUID, ColorwayJpaEntity> rows =
                keepOnly(
                        entity.getColorways(),
                        ColorwayJpaEntity::getId,
                        idsOf(colorways, Colorway::getId));
        for (int i = 0; i < colorways.size(); i++) {
            Colorway colorway = colorways.get(i);
            ColorwayJpaEntity row = rows.get(colorway.getId());
            if (row == null) {
                row = new ColorwayJpaEntity();
                row.setProduct(entity);
                entity.getColorways().add(row);
            }
            apply(colorway, i, row);
        }
    }

    private void apply(Colorway colorway, int sortOrder, ColorwayJpaEntity row) {
        row.setId(colorway.getId());
        row.setCode(colorway.getCode());
        row.setColorName(colorway.getColorName());
        // Sắp xếp để thứ tự trong mảng cố định: Set không có thứ tự, ghi lại sẽ thành UPDATE thừa.
        row.setColorFamilies(colorway.getColorFamilies().stream().sorted().toList());
        row.setListPrice(colorway.getListPrice().amountMinor());
        row.setSalePrice(
                colorway.getSalePrice() == null ? null : colorway.getSalePrice().amountMinor());
        row.setCurrency(colorway.getListPrice().currency().getCurrencyCode());
        row.setSortOrder(sortOrder);
        row.setHidden(colorway.isHidden());
        if (!row.getImages().equals(colorway.getImages())) {
            row.getImages().clear();
            row.getImages().addAll(colorway.getImages());
        }
        row.getBadges().retainAll(colorway.getBadges());
        row.getBadges().addAll(colorway.getBadges());

        Map<UUID, SkuJpaEntity> skuRows =
                keepOnly(row.getSkus(), SkuJpaEntity::getId, idsOf(colorway.getSkus(), Sku::getId));
        for (Sku sku : colorway.getSkus()) {
            SkuJpaEntity skuRow = skuRows.get(sku.getId());
            if (skuRow == null) {
                skuRow = new SkuJpaEntity();
                skuRow.setColorway(row);
                row.getSkus().add(skuRow);
            }
            skuRow.setId(sku.getId());
            skuRow.setCode(sku.getCode());
            skuRow.setSizeLabel(sku.getSize().label());
            skuRow.setSizeOrder(sku.getSize().sortOrder());
            skuRow.setHidden(sku.isHidden());
        }
    }

    /** Xoá khỏi {@code rows} những dòng không còn trong domain, trả các dòng còn lại theo id. */
    private static <T> Map<UUID, T> keepOnly(
            List<T> rows, Function<T, UUID> idOf, Set<UUID> wanted) {
        rows.removeIf(row -> !wanted.contains(idOf.apply(row)));
        return rows.stream().collect(Collectors.toMap(idOf, Function.identity()));
    }

    private static <T> Set<UUID> idsOf(List<T> items, Function<T, UUID> idOf) {
        return items.stream().map(idOf).collect(Collectors.toSet());
    }

    // ---- entity → domain ----

    private Product toDomain(ProductJpaEntity entity) {
        return Product.builder()
                .id(entity.getId())
                .slug(entity.getSlug())
                .name(entity.getName())
                .description(entity.getDescription())
                .line(entity.getLine())
                .gender(entity.getGender())
                .categoryId(entity.getCategoryId())
                .attributes(entity.getAttributes())
                .promotionExcluded(entity.isPromotionExcluded())
                .status(entity.getStatus())
                .releasedAt(entity.getReleasedAt())
                .colorways(entity.getColorways().stream().map(this::toDomain).toList())
                .version(entity.getVersion())
                .build();
    }

    private Colorway toDomain(ColorwayJpaEntity row) {
        Currency currency = Currency.getInstance(row.getCurrency());
        return Colorway.builder()
                .id(row.getId())
                .code(row.getCode())
                .colorName(row.getColorName())
                .colorFamilies(Set.copyOf(row.getColorFamilies()))
                .listPrice(Money.ofMinor(row.getListPrice(), currency))
                .salePrice(
                        row.getSalePrice() == null
                                ? null
                                : Money.ofMinor(row.getSalePrice(), currency))
                .images(new ArrayList<>(row.getImages()))
                .badges(row.getBadges())
                .skus(row.getSkus().stream().map(this::toDomain).toList())
                .hidden(row.isHidden())
                .build();
    }

    private Sku toDomain(SkuJpaEntity row) {
        return Sku.builder()
                .id(row.getId())
                .code(row.getCode())
                .size(new Size(row.getSizeLabel(), row.getSizeOrder()))
                .hidden(row.isHidden())
                .build();
    }
}
