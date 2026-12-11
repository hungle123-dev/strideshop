package com.strideshop.catalog.domain.model;

import com.strideshop.common.domain.util.Preconditions;

/**
 * Cỡ giày/áo: {@code label} để hiển thị, {@code sortOrder} để sắp xếp, vì nhãn như "40 2/3" hay
 * "9.5" sắp theo chữ sẽ sai.
 */
public record Size(String label, int sortOrder) implements Comparable<Size> {

    public Size {
        label = Preconditions.requireNotBlank(label, "label").strip();
    }

    @Override
    public int compareTo(Size other) {
        return Integer.compare(sortOrder, other.sortOrder);
    }
}
