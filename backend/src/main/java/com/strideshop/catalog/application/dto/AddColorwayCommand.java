package com.strideshop.catalog.application.dto;

import java.util.UUID;

import com.strideshop.catalog.domain.model.ColorwayDetails;

/**
 * @param version bản của cả sản phẩm mà admin đã đọc; khác bản đang lưu thì 409
 */
public record AddColorwayCommand(
        UUID adminId, UUID productId, long version, String code, ColorwayDetails details) {}
