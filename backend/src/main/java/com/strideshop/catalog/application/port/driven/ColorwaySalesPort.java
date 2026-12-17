package com.strideshop.catalog.application.port.driven;

import java.util.Map;
import java.util.UUID;

public interface ColorwaySalesPort {

    /** Cộng (âm: trừ, không xuống dưới 0) số đã bán của các phối màu chứa những SKU này. */
    void add(Map<UUID, Integer> quantityBySku);
}
