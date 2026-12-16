package com.strideshop.catalog.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import com.strideshop.catalog.domain.exception.DuplicateSizeException;
import com.strideshop.catalog.domain.exception.InvalidImageException;
import com.strideshop.catalog.domain.exception.InvalidPriceException;
import com.strideshop.catalog.domain.exception.InvalidProductException;
import com.strideshop.common.domain.model.Money;
import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một phiên bản màu của sản phẩm, có mã, ảnh và giá riêng. Thuộc aggregate {@link Product}, tạo qua
 * {@link Product#addColorway}.
 *
 * <p>Bất biến: khi có giá sale thì {@code 0 < salePrice < listPrice}.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Colorway {

    public static final int MAX_IMAGES = 10;

    private static final Pattern CODE_FORMAT = Pattern.compile("[A-Z0-9]{4,12}");

    private UUID id;

    /** Mã bài viết công khai, duy nhất, ví dụ {@code TC3189}; xuất hiện trong URL trang PDP. */
    private String code;

    private String colorName;
    private Set<String> colorFamilies;
    private Money listPrice;

    /** {@code null} khi không sale. */
    private Money salePrice;

    private List<String> images = new ArrayList<>();
    private Set<Badge> badges = EnumSet.noneOf(Badge.class);
    private List<Sku> skus = new ArrayList<>();

    /** Ẩn khỏi cửa hàng cùng mọi SKU của nó. */
    private boolean hidden;

    @Builder
    private static Colorway rehydrate(
            UUID id,
            String code,
            String colorName,
            Set<String> colorFamilies,
            Money listPrice,
            Money salePrice,
            List<String> images,
            Set<Badge> badges,
            List<Sku> skus,
            boolean hidden) {
        Colorway colorway = new Colorway();
        colorway.id = id;
        colorway.code = code;
        colorway.colorName = colorName;
        colorway.colorFamilies = colorFamilies == null ? Set.of() : Set.copyOf(colorFamilies);
        colorway.listPrice = listPrice;
        colorway.salePrice = salePrice;
        colorway.images = images == null ? new ArrayList<>() : new ArrayList<>(images);
        colorway.badges =
                badges == null || badges.isEmpty()
                        ? EnumSet.noneOf(Badge.class)
                        : EnumSet.copyOf(badges);
        colorway.skus = skus == null ? new ArrayList<>() : new ArrayList<>(skus);
        colorway.hidden = hidden;
        return colorway;
    }

    static Colorway create(
            String code, String colorName, Set<String> colorFamilies, Money listPrice) {
        Preconditions.requireNonNull(code, "code");
        if (!CODE_FORMAT.matcher(code).matches()) {
            throw new InvalidProductException("Article code must be 4-12 chars [A-Z0-9]: " + code);
        }
        Colorway colorway = Colorway.builder().id(UUID.randomUUID()).code(code).build();
        colorway.changeColor(colorName, colorFamilies);
        colorway.changePrice(listPrice, null);
        return colorway;
    }

    /** Thay mọi thông tin admin sửa được. Mã giữ nguyên: nó nằm trong URL và trong mã SKU. */
    void edit(ColorwayDetails details) {
        changeColor(details.colorName(), details.colorFamilies());
        changePrice(details.listPrice(), details.salePrice());
        badges.clear();
        details.badges().forEach(this::addBadge);
    }

    private void changeColor(String newColorName, Set<String> newColorFamilies) {
        Preconditions.requireNotBlank(newColorName, "colorName");
        if (newColorFamilies == null || newColorFamilies.isEmpty()) {
            throw new InvalidProductException(
                    "Colorway needs at least one color family for filtering");
        }
        colorName = newColorName.strip();
        colorFamilies = Set.copyOf(newColorFamilies);
    }

    void changeVisibility(boolean newHidden) {
        hidden = newHidden;
    }

    /** Đặt giá gốc và giá sale ({@code null} = không sale). */
    public void changePrice(Money newListPrice, Money newSalePrice) {
        Preconditions.requireNonNull(newListPrice, "listPrice");
        if (newListPrice.isZero()) {
            throw new InvalidPriceException("List price must be positive");
        }
        if (newSalePrice != null
                && (newSalePrice.isZero() || !newSalePrice.isLessThan(newListPrice))) {
            throw new InvalidPriceException(
                    "Sale price must be > 0 and < list price, got "
                            + newSalePrice
                            + " / "
                            + newListPrice);
        }
        this.listPrice = newListPrice;
        this.salePrice = newSalePrice;
    }

    public Sku addSku(Size size) {
        Preconditions.requireNonNull(size, "size");
        Sku sku = Sku.create(code, size);
        // So theo mã: "40 2/3" và "40_2_3" là hai nhãn nhưng ra cùng một mã SKU
        if (skus.stream().anyMatch(s -> s.getCode().equals(sku.getCode()))) {
            throw new DuplicateSizeException(code, size.label());
        }
        skus.add(sku);
        skus.sort(Comparator.comparing(Sku::getSize));
        return sku;
    }

    public void addImage(String url) {
        images.add(Preconditions.requireNotBlank(url, "url").strip());
    }

    /** Thay cả danh sách ảnh theo đúng thứ tự; ảnh đầu là ảnh chính trên thẻ sản phẩm. */
    void changeImages(List<String> urls) {
        if (urls.size() > MAX_IMAGES) {
            throw new InvalidImageException("A colorway has at most " + MAX_IMAGES + " images");
        }
        if (Set.copyOf(urls).size() < urls.size()) {
            throw new InvalidImageException("The same image appears twice");
        }
        images.clear();
        urls.forEach(this::addImage);
    }

    /** Gán badge thủ công. {@link Badge#NEW} được tính từ ngày phát hành nên không gán tay. */
    public void addBadge(Badge badge) {
        if (badge == Badge.NEW) {
            throw new InvalidProductException("NEW badge is derived from release date");
        }
        badges.add(badge);
    }

    public void removeBadge(Badge badge) {
        badges.remove(badge);
    }

    /** Đủ để khách xem và mua: có ảnh và có ít nhất một size đang hiện. */
    boolean isPublishable() {
        return !images.isEmpty() && skus.stream().anyMatch(sku -> !sku.isHidden());
    }

    public OptionalInt discountPercent() {
        return salePrice == null
                ? OptionalInt.empty()
                : OptionalInt.of(salePrice.discountPercentFrom(listPrice));
    }

    public Optional<Sku> findSku(String sizeLabel) {
        return skus.stream().filter(s -> s.getSize().label().equals(sizeLabel)).findFirst();
    }

    public List<String> getImages() {
        return Collections.unmodifiableList(images);
    }

    public Set<Badge> getBadges() {
        return Collections.unmodifiableSet(badges);
    }

    public List<Sku> getSkus() {
        return Collections.unmodifiableList(skus);
    }
}
