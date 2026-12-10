package com.strideshop.catalog.domain;

import java.util.Objects;

/**
 * A size as displayed ({@code label}) plus a numeric {@code sortOrder}, because labels like "40
 * 2/3" or "9.5" do not sort correctly as text.
 */
public record Size(String label, int sortOrder) implements Comparable<Size> {

  public Size {
    Objects.requireNonNull(label, "label");
    if (label.isBlank()) {
      throw new IllegalArgumentException("Size label must not be blank");
    }
    label = label.strip();
  }

  @Override
  public int compareTo(Size other) {
    return Integer.compare(sortOrder, other.sortOrder);
  }
}
