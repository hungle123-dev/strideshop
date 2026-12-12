package com.strideshop.catalog.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.strideshop.catalog.domain.exception.DuplicateColorwayException;
import com.strideshop.catalog.domain.exception.InvalidProductException;
import com.strideshop.catalog.domain.exception.ProductNotPublishableException;
import com.strideshop.common.domain.model.AggregateRoot;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;
import com.strideshop.common.domain.util.StringUtils;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Aggregate root của catalog: một mẫu sản phẩm (ví dụ "Mesa Classic") cùng các colorway và SKU.
 *
 * <p>Bất biến (docs/03 §2.1): mã colorway không trùng trong sản phẩm (trùng toàn hệ thống do DB
 * chặn); chỉ publish được khi có ít nhất một colorway có ảnh và có SKU.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends AggregateRoot<UUID> {

    /** Badge NEW hiện bao lâu sau ngày phát hành (FR-CAT-07). */
    public static final Duration NEW_BADGE_PERIOD = Duration.ofDays(30);

    private UUID id;
    private String slug;
    private String name;

    /** Mô tả dài trên trang PDP; {@code null} khi chưa viết. */
    private String description;

    private ProductLine line;
    private Gender gender;
    private UUID categoryId;
    private Map<String, String> attributes = new LinkedHashMap<>();
    private boolean promotionExcluded;
    private ProductStatus status;

    /** Lần publish đầu tiên; {@code null} khi chưa từng publish. */
    private Instant releasedAt;

    private List<Colorway> colorways = new ArrayList<>();

    @Builder
    private static Product rehydrate(
            UUID id,
            String slug,
            String name,
            String description,
            ProductLine line,
            Gender gender,
            UUID categoryId,
            Map<String, String> attributes,
            boolean promotionExcluded,
            ProductStatus status,
            Instant releasedAt,
            List<Colorway> colorways) {
        Product product = new Product();
        product.id = id;
        product.slug = slug;
        product.name = name;
        product.description = description;
        product.line = line;
        product.gender = gender;
        product.categoryId = categoryId;
        product.attributes =
                attributes == null ? new LinkedHashMap<>() : new LinkedHashMap<>(attributes);
        product.promotionExcluded = promotionExcluded;
        product.status = status;
        product.releasedAt = releasedAt;
        product.colorways = colorways == null ? new ArrayList<>() : new ArrayList<>(colorways);
        return product;
    }

    public static Product draft(String name, ProductLine line, Gender gender, UUID categoryId) {
        Preconditions.requireNotBlank(name, "name");
        Preconditions.requireNonNull(line, "line");
        Preconditions.requireNonNull(gender, "gender");
        Preconditions.requireNonNull(categoryId, "categoryId");
        String slug = StringUtils.toSlug(name);
        if (slug.isEmpty()) {
            throw new InvalidProductException("Product name needs at least one letter or digit");
        }
        return Product.builder()
                .id(UUID.randomUUID())
                .name(name.strip())
                .slug(slug)
                .line(line)
                .gender(gender)
                .categoryId(categoryId)
                .status(ProductStatus.DRAFT)
                .build();
    }

    public Colorway addColorway(
            String code, String colorName, Set<String> colorFamilies, Money listPrice) {
        if (findColorway(code).isPresent()) {
            throw new DuplicateColorwayException(slug, code);
        }
        Colorway colorway = Colorway.create(code, colorName, colorFamilies, listPrice);
        colorways.add(colorway);
        return colorway;
    }

    public Optional<Colorway> findColorway(String code) {
        return colorways.stream().filter(c -> c.getCode().equals(code)).findFirst();
    }

    public void publish(Instant now) {
        Preconditions.requireNonNull(now, "now");
        if (colorways.stream().noneMatch(Colorway::isPublishable)) {
            throw new ProductNotPublishableException(slug);
        }
        status = ProductStatus.PUBLISHED;
        if (releasedAt == null) {
            releasedAt = now;
        }
    }

    /** Đặt mô tả; chuỗi rỗng hoặc toàn khoảng trắng nghĩa là bỏ mô tả. */
    public void describe(String text) {
        description = StringUtils.trimToNull(text);
    }

    public void archive() {
        status = ProductStatus.ARCHIVED;
    }

    public void setAttribute(String key, String value) {
        attributes.put(
                Preconditions.requireNotBlank(key, "key"),
                Preconditions.requireNonNull(value, "value"));
    }

    public void excludeFromPromotions() {
        promotionExcluded = true;
    }

    public boolean isNew(Instant now) {
        return status == ProductStatus.PUBLISHED
                && releasedAt != null
                && now.isBefore(releasedAt.plus(NEW_BADGE_PERIOD));
    }

    /** Badge hiển thị cho một colorway: badge gán tay cộng NEW tự tính. */
    public Set<Badge> badgesOf(Colorway colorway, Instant now) {
        Set<Badge> result = EnumSet.noneOf(Badge.class);
        result.addAll(colorway.getBadges());
        if (isNew(now)) {
            result.add(Badge.NEW);
        }
        return result;
    }

    public Map<String, String> getAttributes() {
        return Collections.unmodifiableMap(attributes);
    }

    public List<Colorway> getColorways() {
        return Collections.unmodifiableList(colorways);
    }
}
