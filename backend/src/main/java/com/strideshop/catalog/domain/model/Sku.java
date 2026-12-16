package com.strideshop.catalog.domain.model;

import java.util.UUID;

import com.strideshop.common.domain.util.Preconditions;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Một colorway ở một cỡ: đơn vị được nhập kho và bán. Thuộc aggregate {@link Product}. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Sku {

    private UUID id;

    /** Mã dễ đọc, duy nhất, ví dụ {@code TC3189-42}. */
    private String code;

    private Size size;

    /** Ẩn khỏi trang sản phẩm và không mua được nữa; đơn và tồn kho cũ vẫn giữ. */
    private boolean hidden;

    @Builder
    private static Sku rehydrate(UUID id, String code, Size size, boolean hidden) {
        Sku sku = new Sku();
        sku.id = id;
        sku.code = code;
        sku.size = size;
        sku.hidden = hidden;
        return sku;
    }

    void changeVisibility(boolean newHidden) {
        hidden = newHidden;
    }

    static Sku create(String colorwayCode, Size size) {
        Preconditions.requireNonNull(size, "size");
        return Sku.builder()
                .id(UUID.randomUUID())
                .code(colorwayCode + "-" + size.label().replaceAll("[^A-Za-z0-9.]", "_"))
                .size(size)
                .build();
    }

    @Override
    public String toString() {
        return code;
    }
}
