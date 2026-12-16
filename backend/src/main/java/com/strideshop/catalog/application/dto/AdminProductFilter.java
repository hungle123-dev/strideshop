package com.strideshop.catalog.application.dto;

import com.strideshop.catalog.domain.model.ProductStatus;

/**
 * Lọc danh sách sản phẩm của admin; trường {@code null} là không lọc.
 *
 * @param text một phần tên sản phẩm, hoặc phần đầu mã colorway; không phân biệt hoa thường
 */
public record AdminProductFilter(ProductStatus status, String text) {}
