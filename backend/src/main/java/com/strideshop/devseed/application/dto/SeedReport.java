package com.strideshop.devseed.application.dto;

/** Kết quả một lần seed; {@code skipped} khi catalog đã có dữ liệu nên không làm gì. */
public record SeedReport(boolean skipped, int products, int colorways, int skus, long millis) {

    public static SeedReport skipped(int existingProducts) {
        return new SeedReport(true, existingProducts, 0, 0, 0);
    }
}
