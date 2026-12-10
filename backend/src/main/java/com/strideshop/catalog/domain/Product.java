package com.strideshop.catalog.domain;

import com.strideshop.shared.domain.DomainException;
import com.strideshop.shared.domain.Money;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Aggregate root of the catalog: a product model (e.g. "Samba OG") with its colorways and SKUs.
 *
 * <p>Invariants (docs/03-domain-model.md §2.1):
 *
 * <ul>
 *   <li>colorway codes are unique within the product (global uniqueness is enforced by the DB);
 *   <li>a product can only be published when at least one colorway has an image and a SKU.
 * </ul>
 */
public final class Product {

  /** How long the NEW badge is shown after release (FR-CAT-07). */
  public static final Duration NEW_BADGE_PERIOD = Duration.ofDays(30);

  private final ProductId id;
  private final Slug slug;
  private final String name;
  private final ProductLine line;
  private final Gender gender;
  private final UUID categoryId;
  private final Map<String, String> attributes = new LinkedHashMap<>();
  private boolean promotionExcluded;
  private ProductStatus status = ProductStatus.DRAFT;
  private Instant releasedAt;
  private final List<Colorway> colorways = new ArrayList<>();

  private Product(ProductId id, String name, ProductLine line, Gender gender, UUID categoryId) {
    this.id = Objects.requireNonNull(id, "id");
    Objects.requireNonNull(name, "name");
    if (name.isBlank()) {
      throw new IllegalArgumentException("Product name must not be blank");
    }
    this.name = name.strip();
    this.slug = Slug.fromName(this.name);
    this.line = Objects.requireNonNull(line, "line");
    this.gender = Objects.requireNonNull(gender, "gender");
    this.categoryId = Objects.requireNonNull(categoryId, "categoryId");
  }

  public static Product draft(
      ProductId id, String name, ProductLine line, Gender gender, UUID categoryId) {
    return new Product(id, name, line, gender, categoryId);
  }

  public Colorway addColorway(
      ArticleCode code, String colorName, Set<String> colorFamilies, Money listPrice) {
    if (colorway(code).isPresent()) {
      throw new DomainException(
          "DUPLICATE_COLORWAY", "Product " + slug + " already has colorway " + code);
    }
    Colorway colorway = new Colorway(code, colorName, colorFamilies, listPrice);
    colorways.add(colorway);
    return colorway;
  }

  public Optional<Colorway> colorway(ArticleCode code) {
    return colorways.stream().filter(c -> c.code().equals(code)).findFirst();
  }

  public void publish(Instant now) {
    Objects.requireNonNull(now, "now");
    if (colorways.stream().noneMatch(Colorway::isPublishable)) {
      throw new DomainException(
          "PRODUCT_NOT_PUBLISHABLE",
          "Product " + slug + " needs at least one colorway with an image and a size");
    }
    status = ProductStatus.PUBLISHED;
    if (releasedAt == null) {
      releasedAt = now;
    }
  }

  public void archive() {
    status = ProductStatus.ARCHIVED;
  }

  public void setAttribute(String key, String value) {
    attributes.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
  }

  public void excludeFromPromotions() {
    promotionExcluded = true;
  }

  public boolean isNew(Instant now) {
    return status == ProductStatus.PUBLISHED
        && releasedAt != null
        && now.isBefore(releasedAt.plus(NEW_BADGE_PERIOD));
  }

  /** Badges to display for one of this product's colorways: manual ones plus derived NEW. */
  public Set<Badge> badgesOf(Colorway colorway, Instant now) {
    Set<Badge> result = EnumSet.noneOf(Badge.class);
    result.addAll(colorway.badges());
    if (isNew(now)) {
      result.add(Badge.NEW);
    }
    return result;
  }

  public ProductId id() {
    return id;
  }

  public Slug slug() {
    return slug;
  }

  public String name() {
    return name;
  }

  public ProductLine line() {
    return line;
  }

  public Gender gender() {
    return gender;
  }

  public UUID categoryId() {
    return categoryId;
  }

  public Map<String, String> attributes() {
    return Collections.unmodifiableMap(attributes);
  }

  public boolean isPromotionExcluded() {
    return promotionExcluded;
  }

  public ProductStatus status() {
    return status;
  }

  public Optional<Instant> releasedAt() {
    return Optional.ofNullable(releasedAt);
  }

  public List<Colorway> colorways() {
    return Collections.unmodifiableList(colorways);
  }
}
