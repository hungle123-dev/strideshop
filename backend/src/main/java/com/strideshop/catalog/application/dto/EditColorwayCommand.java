package com.strideshop.catalog.application.dto;

import java.util.UUID;

import com.strideshop.catalog.domain.model.ColorwayDetails;

/**
 * @param version bản của cả sản phẩm mà admin đã đọc; khác bản đang lưu thì 409
 */
public record EditColorwayCommand(
        UUID adminId, UUID colorwayId, long version, ColorwayDetails details, boolean hidden) {}
