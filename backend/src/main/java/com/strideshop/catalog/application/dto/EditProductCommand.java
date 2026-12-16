package com.strideshop.catalog.application.dto;

import java.util.UUID;

import com.strideshop.catalog.domain.model.ProductDetails;

/**
 * @param version bản của cả sản phẩm mà admin đã đọc; khác bản đang lưu thì 409
 */
public record EditProductCommand(
        UUID adminId, UUID productId, long version, ProductDetails details) {}
