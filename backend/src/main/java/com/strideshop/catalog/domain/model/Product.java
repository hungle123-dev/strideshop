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

import com.strideshop.catalog.domain.exception.CatalogSkuNotFoundException;
import com.strideshop.catalog.domain.exception.ColorwayNotFoundException;
import com.strideshop.catalog.domain.exception.ColorwayNotReadyException;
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
 * chặn); chỉ publish được khi có ít nhất một colorway đang hiện, và mọi colorway đang hiện đều có
 * ảnh và có SKU. Không xóa colorway hay SKU, chỉ ẩn: đơn hàng và tồn kho còn trỏ tới chúng.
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

    /** Bản đang lưu trong DB, tính cả colorway và SKU; admin gửi lại số này khi sửa (ADM-01). */
    private long version;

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
            List<Colorway> colorways,
            long version) {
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
        product.version = version;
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

    public static Product draft(ProductDetails details) {
        Product product =
                draft(details.name(), details.line(), details.gender(), details.categoryId());
        product.edit(details);
        return product;
    }

    /** Thay toàn bộ thông tin chung. {@code slug} giữ nguyên dù tên đổi: URL cũ vẫn dùng được. */
    public void edit(ProductDetails details) {
        name = Preconditions.requireNotBlank(details.name(), "name").strip();
        line = Preconditions.requireNonNull(details.line(), "line");
        gender = Preconditions.requireNonNull(details.gender(), "gender");
        categoryId = Preconditions.requireNonNull(details.categoryId(), "categoryId");
        describe(details.description());
        attributes.clear();
        details.attributes().forEach(this::setAttribute);
        promotionExcluded = details.promotionExcluded();
    }

    /**
     * Thêm colorway từ màn hình admin. Sản phẩm đang bán thì colorway mới bắt đầu ở trạng thái ẩn:
     * lúc này nó chưa có ảnh và size, hiện ra ngay thì khách thấy một card trống.
     */
    public Colorway addColorway(String code, ColorwayDetails details) {
        Colorway colorway =
                addColorway(
                        code, details.colorName(), details.colorFamilies(), details.listPrice());
        colorway.edit(details);
        colorway.changeVisibility(status == ProductStatus.PUBLISHED);
        return colorway;
    }

    public void editColorway(UUID colorwayId, ColorwayDetails details, boolean hidden) {
        Colorway colorway = colorwayById(colorwayId);
        colorway.edit(details);
        boolean appears = colorway.isHidden() && !hidden;
        if (appears && status == ProductStatus.PUBLISHED && !colorway.isPublishable()) {
            throw new ColorwayNotReadyException(colorway.getCode());
        }
        colorway.changeVisibility(hidden);
    }

    /**
     * Thêm, bỏ, đổi thứ tự ảnh: gửi cả danh sách mới. Colorway đang bán phải còn ít nhất một ảnh.
     */
    public void changeColorwayImages(UUID colorwayId, List<String> urls) {
        Colorway colorway = colorwayById(colorwayId);
        if (urls.isEmpty() && status == ProductStatus.PUBLISHED && !colorway.isHidden()) {
            throw new ColorwayNotReadyException(colorway.getCode());
        }
        colorway.changeImages(urls);
    }

    public Sku addSku(UUID colorwayId, Size size) {
        return colorwayById(colorwayId).addSku(size);
    }

    public void changeSkuVisibility(UUID skuId, boolean hidden) {
        colorways.stream()
                .flatMap(colorway -> colorway.getSkus().stream())
                .filter(sku -> sku.getId().equals(skuId))
                .findFirst()
                .orElseThrow(() -> new CatalogSkuNotFoundException(skuId))
                .changeVisibility(hidden);
    }

    private Colorway colorwayById(UUID colorwayId) {
        return colorways.stream()
                .filter(colorway -> colorway.getId().equals(colorwayId))
                .findFirst()
                .orElseThrow(() -> new ColorwayNotFoundException(colorwayId));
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
        List<Colorway> visible = colorways.stream().filter(c -> !c.isHidden()).toList();
        if (visible.stream().noneMatch(Colorway::isPublishable)) {
            throw new ProductNotPublishableException(slug);
        }
        // Còn một colorway đang hiện mà thiếu ảnh hay size thì khách thấy một card trống
        visible.stream()
                .filter(c -> !c.isPublishable())
                .findFirst()
                .ifPresent(
                        c -> {
                            throw new ColorwayNotReadyException(c.getCode());
                        });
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
