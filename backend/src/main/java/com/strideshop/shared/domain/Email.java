package com.strideshop.shared.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Normalized email address (trimmed, lowercase). Used by customer accounts and guest orders.
 *
 * <p>Validation is deliberately simple: the only real proof an address works is a delivered email.
 * {@link #toString()} is masked because emails are personal data and must not end up in logs
 * (docs/11-observability.md §1); use {@link #value()} when the full address is needed.
 */
public record Email(String value) {

  private static final int MAX_LENGTH = 254;
  private static final Pattern FORMAT = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

  public Email {
    Objects.requireNonNull(value, "value");
    value = value.strip().toLowerCase(Locale.ROOT);
    if (value.length() > MAX_LENGTH || !FORMAT.matcher(value).matches()) {
      throw new IllegalArgumentException("Invalid email address");
    }
  }

  public static Email of(String raw) {
    return new Email(raw);
  }

  @Override
  public String toString() {
    int at = value.indexOf('@');
    return value.charAt(0) + "***" + value.substring(at);
  }
}
