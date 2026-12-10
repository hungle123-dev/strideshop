package com.strideshop.catalog.domain;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** URL-friendly identifier, e.g. {@code samba-og-shoes}. */
public record Slug(String value) {

  private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
  private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
  private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

  public Slug {
    Objects.requireNonNull(value, "value");
    if (!FORMAT.matcher(value).matches()) {
      throw new IllegalArgumentException("Invalid slug: '" + value + "'");
    }
  }

  /** Builds a slug from a display name; strips Vietnamese diacritics ("Đường" → "duong"). */
  public static Slug fromName(String name) {
    Objects.requireNonNull(name, "name");
    String ascii =
        COMBINING_MARKS
            .matcher(Normalizer.normalize(name, Normalizer.Form.NFD))
            .replaceAll("")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .toLowerCase(Locale.ROOT);
    String dashed = NON_ALNUM.matcher(ascii).replaceAll("-").replaceAll("^-+|-+$", "");
    return new Slug(dashed);
  }

  @Override
  public String toString() {
    return value;
  }
}
