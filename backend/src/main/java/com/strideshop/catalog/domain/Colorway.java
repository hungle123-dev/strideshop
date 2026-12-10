package com.strideshop.catalog.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Money;
import com.strideshop.shared.domain.SkuId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * One color version of a product, with its own code, images and price. Entity inside the {@link
 * Product} aggregate — create it through {@link Product#addColorway}.
 *
 * <p>Invariant: {@code 0 < salePrice < listPrice} when a sale price is set.
 */
public final class Colorway {

  private final ArticleCode code;
  private final String colorName;
  private final Set<String> colorFamilies;
  private Money listPrice;
  private Money salePrice; // nullable: not on sale
  private final List<String> images = new ArrayList<>();
  private final Set<Badge> badges = EnumSet.noneOf(Badge.class);
  private final List<Sku> skus = new ArrayList<>();

  Colorway(ArticleCode code, String colorName, Set<String> colorFamilies, Money listPrice) {
    this.code = Objects.requireNonNull(code, "code");
    this.colorName = requireText(colorName, "colorName");
    Objects.requireNonNull(colorFamilies, "colorFamilies");
    if (colorFamilies.isEmpty()) {
      throw new IllegalArgumentException("Colorway needs at least one color family for filtering");
    }
    this.colorFamilies = Set.copyOf(colorFamilies);
    changePrice(listPrice, null);
  }

  /** Sets list price and optional sale price ({@code null} = not on sale). */
  public void changePrice(Money newListPrice, Money newSalePrice) {
    Objects.requireNonNull(newListPrice, "listPrice");
    if (newListPrice.isZero()) {
      throw new DomainException("INVALID_PRICE", "List price must be positive");
    }
    if (newSalePrice != null && (newSalePrice.isZero() || !newSalePrice.isLessThan(newListPrice))) {
      throw new DomainException(
          "INVALID_PRICE",
          "Sale price must be > 0 and < list price, got " + newSalePrice + " / " + newListPrice);
    }
    this.listPrice = newListPrice;
    this.salePrice = newSalePrice;
  }

  public Sku addSku(Size size) {
    boolean exists = skus.stream().anyMatch(s -> s.size().label().equals(size.label()));
    if (exists) {
      throw new DomainException(
          "DUPLICATE_SIZE", "Colorway " + code + " already has size " + size.label());
    }
    Sku sku = new Sku(SkuId.newId(), code, size);
    skus.add(sku);
    skus.sort(Comparator.comparing(Sku::size));
    return sku;
  }

  public void addImage(String url) {
    images.add(requireText(url, "url"));
  }

  /** Assigns a manual badge. {@link Badge#NEW} is computed from the release date instead. */
  public void addBadge(Badge badge) {
    if (badge == Badge.NEW) {
      throw new IllegalArgumentException("NEW badge is derived from release date");
    }
    badges.add(badge);
  }

  public void removeBadge(Badge badge) {
    badges.remove(badge);
  }

  boolean isPublishable() {
    return !images.isEmpty() && !skus.isEmpty();
  }

  public Money effectivePrice() {
    return salePrice != null ? salePrice : listPrice;
  }

  public boolean isOnSale() {
    return salePrice != null;
  }

  public OptionalInt discountPercent() {
    return salePrice == null
        ? OptionalInt.empty()
        : OptionalInt.of(salePrice.discountPercentFrom(listPrice));
  }

  public Optional<Sku> sku(String sizeLabel) {
    return skus.stream().filter(s -> s.size().label().equals(sizeLabel)).findFirst();
  }

  public ArticleCode code() {
    return code;
  }

  public String colorName() {
    return colorName;
  }

  public Set<String> colorFamilies() {
    return colorFamilies;
  }

  public Money listPrice() {
    return listPrice;
  }

  public Optional<Money> salePrice() {
    return Optional.ofNullable(salePrice);
  }

  public List<String> images() {
    return Collections.unmodifiableList(images);
  }

  public Set<Badge> badges() {
    return Collections.unmodifiableSet(badges);
  }

  public List<Sku> skus() {
    return Collections.unmodifiableList(skus);
  }

  private static String requireText(String value, String name) {
    Objects.requireNonNull(value, name);
    if (value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return value.strip();
  }
}
