package com.strideshop.shared.domain;

import java.util.Objects;

/**
 * A business rule was violated. {@link #code()} is a stable, machine-readable error code that the
 * API layer exposes as-is (see docs/06-api-design.md §3), e.g. {@code INSUFFICIENT_STOCK}.
 */
public class DomainException extends RuntimeException {

  private final String code;

  public DomainException(String code, String message) {
    super(message);
    this.code = Objects.requireNonNull(code, "code");
  }

  public String code() {
    return code;
  }
}
