package com.strideshop.catalog.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/** Public, unique code of a colorway, e.g. {@code KK3189}. Appears in PDP URLs. */
public record ArticleCode(String value) {

  private static final Pattern FORMAT = Pattern.compile("[A-Z0-9]{4,12}");

  public ArticleCode {
    Objects.requireNonNull(value, "value");
    if (!FORMAT.matcher(value).matches()) {
      throw new IllegalArgumentException("Article code must be 4-12 chars [A-Z0-9]: " + value);
    }
  }

  @Override
  public String toString() {
    return value;
  }
}
