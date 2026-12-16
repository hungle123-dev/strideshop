package com.strideshop.catalog.application.dto;

import java.util.UUID;

import com.strideshop.catalog.domain.model.Size;

/**
 * @param version bản của cả sản phẩm mà admin đã đọc; khác bản đang lưu thì 409
 */
public record AddSkuCommand(UUID adminId, UUID colorwayId, long version, Size size) {}
